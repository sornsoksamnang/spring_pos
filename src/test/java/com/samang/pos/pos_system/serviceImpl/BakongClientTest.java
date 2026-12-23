package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.config.BakongProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.UnknownHostException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Answers in the shape the Bakong Open API documents, from a mock server: no real quota is used. */
class BakongClientTest {
    private static final String URL = "https://api-bakong.nbc.gov.kh/v1/check_transaction_by_md5";
    private static final String MD5 = "aa5a77b415cdbc0dbf09d31b69b47033";

    private static BakongProperties properties(String token, int dailyLimit) {
        return new BakongProperties("samnang_pos@aclb", token, null, null, null, null, Duration.ZERO, dailyLimit);
    }

    private record Setup(BakongClient client, MockRestServiceServer server) {
    }

    private static Setup setup(BakongProperties properties) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Setup(new BakongClient(properties, builder), server);
    }

    private static Setup setup() {
        return setup(properties("token-123", 90));
    }

    @Test
    void paid_returnsBakongsTransaction() {
        Setup s = setup();
        s.server().expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andExpect(content().json("{\"md5\":\"9a60bb32c9c1ff0180bf37cc1687c4be\"}"))
                .andRespond(withSuccess("""
                        {"responseCode":0,"responseMessage":"Getting transaction successfully.","errorCode":null,
                         "data":{"hash":"8465d722d7d5065f2886b0dd8bbbe5a8a4c0f7bc","fromAccountId":"dara@abaa",
                                 "toAccountId":"samnang_pos@aclb","currency":"USD","amount":12.5,
                                 "description":"","createdDateMs":1766383210000,"acknowledgedDateMs":1766383212000,
                                 "trackingStatus":null,"receiverBank":null}}""", MediaType.APPLICATION_JSON));

        BakongClient.Check check = s.client().checkByMd5("9a60bb32c9c1ff0180bf37cc1687c4be");

        assertThat(check.outcome()).isEqualTo(BakongClient.Outcome.PAID);
        assertThat(check.transaction().hash()).isEqualTo("8465d722d7d5065f2886b0dd8bbbe5a8a4c0f7bc");
        assertThat(check.transaction().fromAccountId()).isEqualTo("dara@abaa");
        assertThat(check.transaction().amount()).isEqualByComparingTo("12.50");
        assertThat(check.transaction().acknowledgedDateMs()).isEqualTo(1766383212000L);
        s.server().verify();
    }

    @Test
    void notFound_isNotPaid() {
        Setup s = setup();
        s.server().expect(requestTo(URL)).andRespond(withSuccess("""
                {"responseCode":1,"responseMessage":"Transaction could not be found. Please check and try again.",
                 "errorCode":1,"data":null}""", MediaType.APPLICATION_JSON));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.NOT_PAID);
    }

    // Bakong's quota answer, as seen in CEC-Electronic: it must not read as "not paid", or a paid QR could expire.
    @Test
    void bakongsDailyLimit_isUnknownNotUnpaid() {
        Setup s = setup();
        s.server().expect(requestTo(URL)).andRespond(withSuccess("""
                {"responseCode":1,"responseMessage":"Daily request limit of 100 exceeded. Please try again tomorrow.",
                 "errorCode":17}""", MediaType.APPLICATION_JSON));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
    }

    @Test
    void httpErrors_areUnknown() {
        Setup s = setup();
        s.server().expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        s.server().expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("<html>oops</html>"));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
    }

    @Test
    void networkFailures_areRetried_thenUnknown_neverThrown() {
        Setup s = setup();
        s.server().expect(ExpectedCount.times(3), requestTo(URL))
                .andRespond(withException(new UnknownHostException("api-bakong.nbc.gov.kh")));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
        s.server().verify();
    }

    @Test
    void aNetworkHiccup_thenAnAnswer_isTheAnswer() {
        Setup s = setup();
        s.server().expect(requestTo(URL)).andRespond(withException(new IOException("connection reset")));
        s.server().expect(requestTo(URL)).andRespond(withSuccess(
                "{\"responseCode\":1,\"errorCode\":1}", MediaType.APPLICATION_JSON));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.NOT_PAID);
    }

    @Test
    void stopsAskingAtTheDailyLimit() {
        Setup s = setup(properties("token-123", 2));
        s.server().expect(ExpectedCount.times(2), requestTo(URL))
                .andRespond(withSuccess("{\"responseCode\":1,\"errorCode\":1}", MediaType.APPLICATION_JSON));

        s.client().checkByMd5(MD5);
        s.client().checkByMd5(MD5);
        BakongClient.Check third = s.client().checkByMd5(MD5);

        assertThat(third.outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
        assertThat(s.client().checksToday()).isEqualTo(2);
        s.server().verify();
    }

    @Test
    void withoutAToken_neverCallsBakong() {
        Setup s = setup(properties("", 90));

        assertThat(s.client().checkByMd5(MD5).outcome()).isEqualTo(BakongClient.Outcome.UNKNOWN);
        s.server().verify();
    }
}
