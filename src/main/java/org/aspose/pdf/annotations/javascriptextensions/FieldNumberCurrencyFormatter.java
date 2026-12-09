package org.aspose.pdf.annotations.javascriptextensions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats a numeric form field using Acrobat-style separator and sign options. */
public class FieldNumberCurrencyFormatter {
    /** Creates a number and currency formatter. */
    public FieldNumberCurrencyFormatter() { }

    /**
     * Formats a numeric value with the supplied currency and separator style.
     * @param precision number of fractional digits
     * @param separatorStyle separator style from 0 to 4
     * @param negativeStyle negative style from 0 to 3
     * @param currencySymbol currency text, or an empty string
     * @param prependCurrency whether the currency precedes the value
     * @param fieldValue decimal value in invariant notation
     * @return the formatted value
     */
    public String format(int precision, int separatorStyle, int negativeStyle, String currencySymbol,
                         boolean prependCurrency, String fieldValue) {
        if (negativeStyle < 0 || negativeStyle > 3) throw new IllegalArgumentException("Invalid negative style");
        BigDecimal number = new BigDecimal(fieldValue);
        String digits = formatMagnitude(number.abs(), precision, separatorStyle);
        String currency = currencySymbol == null ? "" : currencySymbol;
        String result = prependCurrency ? currency + digits : digits + currency;
        if (number.signum() < 0) {
            if (negativeStyle == 0) result = "-" + result;
            else if (negativeStyle >= 2) result = "(" + result + ")";
        }
        return result;
    }

    static String formatMagnitude(BigDecimal number, int precision, int style) {
        if (precision < 0 || precision > 100 || style < 0 || style > 4)
            throw new IllegalArgumentException("Invalid precision or separator style");
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setDecimalSeparator(style == 2 || style == 3 ? ',' : '.');
        symbols.setGroupingSeparator(style == 2 ? '.' : style == 4 ? '\'' : ',');
        DecimalFormat formatter = new DecimalFormat("0", symbols);
        formatter.setGroupingUsed(style == 0 || style == 2 || style == 4);
        formatter.setGroupingSize(3);
        formatter.setMinimumFractionDigits(precision);
        formatter.setMaximumFractionDigits(precision);
        formatter.setRoundingMode(RoundingMode.HALF_UP);
        return formatter.format(number);
    }
}
