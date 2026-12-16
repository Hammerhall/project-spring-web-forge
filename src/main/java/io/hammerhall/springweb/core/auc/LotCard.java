package io.hammerhall.springweb.core.auc;

/** Карточка лота для показа: цены — строками «125000.00». */
public record LotCard(int number, String title, String department, String startPrice,
                      String estimateLow, String estimateHigh, String state, long version) {}
