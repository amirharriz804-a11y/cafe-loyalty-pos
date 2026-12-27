package util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PointsCalculator {
    // Default rules: 6% SST/tax, RM1 = 10 points earned, 100 points = RM1.00 discount
    public static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.06");
    public static final int POINTS_PER_RM = 10;
    public static final int POINTS_PER_RM_REDEMPTION = 100;

    private PointsCalculator() {
    }
s
    public static BigDecimal calculateTax(BigDecimal subtotal, BigDecimal taxRate) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal rate = (taxRate == null) ? DEFAULT_TAX_RATE : taxRate;
        return subtotal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateRedemptionDiscount(int pointsRedeemed) {
        if (pointsRedeemed <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(pointsRedeemed)
                .divide(BigDecimal.valueOf(POINTS_PER_RM_REDEMPTION), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateTotal(BigDecimal subtotal, BigDecimal taxAmount, BigDecimal discountAmount) {
        BigDecimal sub = (subtotal == null) ? BigDecimal.ZERO : subtotal;
        BigDecimal tax = (taxAmount == null) ? BigDecimal.ZERO : taxAmount;
        BigDecimal disc = (discountAmount == null) ? BigDecimal.ZERO : discountAmount;

        BigDecimal total = sub.add(tax).subtract(disc);
        return total.compareTo(BigDecimal.ZERO) < 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : total.setScale(2, RoundingMode.HALF_UP);
    }

    public static int calculatePointsEarned(BigDecimal netPayableAmount) {
        if (netPayableAmount == null || netPayableAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        return netPayableAmount.multiply(BigDecimal.valueOf(POINTS_PER_RM))
                .setScale(0, RoundingMode.FLOOR)
                .intValue();
    }

    public static int maxRedeemablePoints(int availablePoints, BigDecimal subtotalPlusTax) {
        if (availablePoints <= 0 || subtotalPlusTax == null || subtotalPlusTax.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        int maxByOrder = subtotalPlusTax.multiply(BigDecimal.valueOf(POINTS_PER_RM_REDEMPTION))
                .setScale(0, RoundingMode.FLOOR)
                .intValue();
        return Math.min(availablePoints, maxByOrder);
    }
}