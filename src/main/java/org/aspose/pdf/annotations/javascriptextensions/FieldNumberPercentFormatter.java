package org.aspose.pdf.annotations.javascriptextensions;

import java.math.BigDecimal;

/** Formats a numeric form value as a percentage. */
public class FieldNumberPercentFormatter {
    /** Creates a percentage formatter. */
    public FieldNumberPercentFormatter() { }

    /**
     * Formats the value multiplied by 100 as a percentage.
     * @param precision fractional digit count
     * @param separatorStyle separator style from 0 to 4
     * @param prependPercent whether the percent sign precedes the number
     * @param fieldValue decimal value in invariant notation
     * @return the formatted percentage
     */
    public String format(int precision, int separatorStyle, boolean prependPercent, String fieldValue) {
        BigDecimal value = new BigDecimal(fieldValue).movePointRight(2);
        String number = (value.signum() < 0 ? "-" : "")
                + FieldNumberCurrencyFormatter.formatMagnitude(value.abs(), precision, separatorStyle);
        return prependPercent ? "%" + number : number + "%";
    }
}
