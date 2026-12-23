package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Чек, каким его отдаёт библиотека производителя касс: обычный класс с методами {@code get…}. Магазину он не принадлежит,
 * править его нельзя.
 */
public class FiscalSlip {
    private final long fiscalNumber;
    private final BigDecimal totalSum;
    private final Instant printedAt;
    private final String deviceSerial;
    private final String cashierInn;

    public FiscalSlip(long fiscalNumber, BigDecimal totalSum, Instant printedAt, String deviceSerial, String cashierInn) {
        this.fiscalNumber = fiscalNumber;
        this.totalSum = totalSum;
        this.printedAt = printedAt;
        this.deviceSerial = deviceSerial;
        this.cashierInn = cashierInn;
    }

    /** Номер чека. */
    public long getFiscalNumber() { return fiscalNumber; }

    /** Сумма чека, два знака после точки. */
    public BigDecimal getTotalSum() { return totalSum; }

    /** Когда напечатан. */
    public Instant getPrintedAt() { return printedAt; }

    /** Серийный номер кассы — для мастера. */
    public String getDeviceSerial() { return deviceSerial; }

    /** ИНН кассира — для налоговой. */
    public String getCashierInn() { return cashierInn; }
}
