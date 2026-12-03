package ca.yorku.group12.eecs4413.reservation.model;

import java.math.BigDecimal;

public class Price {
	
	private final BigDecimal subtotal;
    private final int taxRate;
    private final BigDecimal taxAmount;
    private final BigDecimal total;
    private final String currency;

    public Price(BigDecimal subtotal, int taxRate, BigDecimal taxAmount, BigDecimal total, String currency) {
        this.subtotal = subtotal;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.total = total;
        this.currency = currency;
    }

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public int getTaxRate() {
		return taxRate;
	}

	public BigDecimal getTaxAmount() {
		return taxAmount;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public String getCurrency() {
		return currency;
	}
}
