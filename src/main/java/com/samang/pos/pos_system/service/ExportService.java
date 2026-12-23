package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.util.DateRange;

/** Spreadsheet-ready CSV files (UTF-8 with a byte order mark, so Excel shows riel and Khmer names). */
public interface ExportService {
    byte[] sales(DateRange range);

    byte[] saleItems(DateRange range);

    byte[] products();
}
