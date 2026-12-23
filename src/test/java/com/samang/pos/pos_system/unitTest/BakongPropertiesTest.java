package com.samang.pos.pos_system.unitTest;

import com.samang.pos.pos_system.config.BakongProperties;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class BakongPropertiesTest {

    private static String jwt(long exp) {
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        return b64.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + b64.encodeToString(("{\"data\":{\"id\":\"x\"},\"iat\":1,\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8))
                + ".signature";
    }

    private static BakongProperties withToken(String token) {
        return new BakongProperties("shop@aclb", token, null, null, null, null, null, null);
    }

    @Test
    void anExpiredToken_stillShowsQrs_butCantConfirmThem() {
        Instant past = Instant.now().minusSeconds(3600);
        BakongProperties props = withToken(jwt(past.getEpochSecond()));

        assertThat(props.tokenExpiresAt()).contains(Instant.ofEpochSecond(past.getEpochSecond()));
        assertThat(props.configured()).isTrue();
        assertThat(props.canConfirm()).isFalse();
    }

    @Test
    void theAccountAlone_isEnoughToShowQrs_likeCec() {
        BakongProperties props = withToken("");
        assertThat(props.configured()).isTrue();
        assertThat(props.canConfirm()).isFalse();
        assertThat(new BakongProperties("", "token", null, null, null, null, null, null).configured()).isFalse();
    }

    @Test
    void aValidToken_orOneWithoutADate_confirms() {
        assertThat(withToken(jwt(Instant.now().plusSeconds(86_400).getEpochSecond())).canConfirm()).isTrue();
        assertThat(withToken("not-a-jwt").canConfirm()).isTrue();
        assertThat(withToken("not-a-jwt").tokenExpiresAt()).isEmpty();
        assertThat(withToken("a.%%%.c").tokenExpiresAt()).isEmpty();
    }
}
