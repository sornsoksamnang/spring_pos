package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.service.ExportService;
import com.samang.pos.pos_system.util.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Admin only (see SecurityConfig). Dates are yyyy-MM-dd, both days included, default today. */
@RestController
@RequiredArgsConstructor
@RequestMapping("exports")
public class ExportController {
    private static final MediaType CSV = new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8);

    private final ExportService exportService;

    @GetMapping("sales.csv")
    public ResponseEntity<byte[]> sales(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return file("sales-" + span(range), exportService.sales(range));
    }

    @GetMapping("sale-items.csv")
    public ResponseEntity<byte[]> saleItems(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return file("sale-items-" + span(range), exportService.saleItems(range));
    }

    @GetMapping("products.csv")
    public ResponseEntity<byte[]> products() {
        return file("products-" + LocalDate.now(), exportService.products());
    }

    private static String span(DateRange range) {
        return range.from().equals(range.to()) ? range.from().toString() : range.from() + "-to-" + range.to();
    }

    private static ResponseEntity<byte[]> file(String name, byte[] body) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name + ".csv").build().toString())
                .body(body);
    }
}
