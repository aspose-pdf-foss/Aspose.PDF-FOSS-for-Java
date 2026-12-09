package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfString;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.TimeZone;
import java.util.logging.Logger;

/**
 * Wraps the PDF document information dictionary (ISO 32000-1:2008, §14.3.3).
 * <p>
 * Provides access to metadata fields such as Title, Author, Subject, Keywords,
 * Creator, Producer, CreationDate, and ModDate. Date fields are stored as
 * PDF date strings and converted to {@link Date} via {@link PdfString#getAsDate()}.
 * </p>
 */
public class DocumentInfo {

    private static final Logger LOG = Logger.getLogger(DocumentInfo.class.getName());

    private final PdfDictionary dict;
    private TimeZone pendingModTimeZone;

    /**
     * Creates a DocumentInfo wrapper around the given /Info dictionary.
     *
     * @param infoDict the /Info dictionary from the trailer
     * @throws IllegalArgumentException if infoDict is null
     */
    public DocumentInfo(PdfDictionary infoDict) {
        if (infoDict == null) {
            throw new IllegalArgumentException("Info dictionary must not be null");
        }
        this.dict = infoDict;
        LOG.fine(() -> "DocumentInfo created with " + dict.size() + " entries");
    }

    /** Returns the value of an information-dictionary entry.
     * @param key entry name
     * @return the string value, or null if absent
     */
    public String get_Item(String key) {
        if (key == null) throw new IllegalArgumentException("Key must not be null");
        return dict.getString(key);
    }

    /** Sets a custom or standard information-dictionary entry.
     * @param key entry name
     * @param value string value, or null to remove the entry
     */
    public void set_Item(String key, String value) {
        if (key == null) throw new IllegalArgumentException("Key must not be null");
        setStringValue(key, value);
    }

    /** Tests whether an information-dictionary entry exists.
     * @param key entry name
     * @return true when the entry exists
     */
    public boolean containsKey(String key) {
        if (key == null) throw new IllegalArgumentException("Key must not be null");
        return dict.containsKey(key);
    }

    /**
     * Returns the document title, or null if not set.
     *
     * @return the title string, or null
     */
    public String getTitle() {
        return dict.getString("Title");
    }

    /**
     * Sets the document title.
     *
     * @param title the title string
     */
    public void setTitle(String title) {
        setStringValue("Title", title);
    }

    /**
     * Returns the document author, or null if not set.
     *
     * @return the author string, or null
     */
    public String getAuthor() {
        return dict.getString("Author");
    }

    /**
     * Sets the document author.
     *
     * @param author the author string
     */
    public void setAuthor(String author) {
        setStringValue("Author", author);
    }

    /**
     * Returns the document subject, or null if not set.
     *
     * @return the subject string, or null
     */
    public String getSubject() {
        return dict.getString("Subject");
    }

    /**
     * Sets the document subject.
     *
     * @param subject the subject string
     */
    public void setSubject(String subject) {
        setStringValue("Subject", subject);
    }

    /**
     * Returns the document keywords, or null if not set.
     *
     * @return the keywords string, or null
     */
    public String getKeywords() {
        return dict.getString("Keywords");
    }

    /**
     * Sets the document keywords.
     *
     * @param keywords the keywords string
     */
    public void setKeywords(String keywords) {
        setStringValue("Keywords", keywords);
    }

    /**
     * Returns the creator application name, or null if not set.
     *
     * @return the creator string, or null
     */
    public String getCreator() {
        return dict.getString("Creator");
    }

    /**
     * Sets the creator application name.
     *
     * @param creator the creator string
     */
    public void setCreator(String creator) {
        setStringValue("Creator", creator);
    }

    /**
     * Returns the producer application name, or null if not set.
     *
     * @return the producer string, or null
     */
    public String getProducer() {
        return dict.getString("Producer");
    }

    /**
     * Sets the producer application name.
     *
     * @param producer the producer string
     */
    public void setProducer(String producer) {
        setStringValue("Producer", producer);
    }

    /**
     * Returns the document creation date, or null if not set or not parseable.
     *
     * @return the creation date, or null
     */
    public Date getCreationDate() {
        return getDateValue("CreationDate");
    }

    /**
     * Sets the document creation date.
     *
     * @param date the creation date
     */
    public void setCreationDate(Date date) {
        setDateValue("CreationDate", date);
    }

    /**
     * Returns the document modification date, or null if not set or not parseable.
     *
     * @return the modification date, or null
     */
    public Date getModDate() {
        return getDateValue("ModDate");
    }

    /**
     * Sets the document modification date.
     *
     * @param date the modification date
     */
    public void setModDate(Date date) {
        setDateValue("ModDate", date);
        if (date != null && pendingModTimeZone != null) applyModTimeZone(pendingModTimeZone);
    }

    /**
     * Returns the time zone parsed from the /CreationDate PDF date string.
     * <p>
     * PDF date format: {@code D:YYYYMMDDHHmmSSOHH'mm'} where O is + or - or Z.
     * If no timezone offset is present, returns the system default timezone.
     * </p>
     *
     * @return the timezone from the creation date, or the system default if not parseable
     */
    public TimeZone getCreationTimeZone() {
        PdfBase obj = dict.get("CreationDate");
        if (!(obj instanceof PdfString)) {
            return TimeZone.getDefault();
        }
        String dateStr = ((PdfString) obj).getString();
        return parseTimeZone(dateStr);
    }

    /** Returns the offset recorded in the modification date.
     * @return the offset in milliseconds, or the system default offset when unavailable
     */
    public double getModTimeZone() {
        PdfBase obj = dict.get("ModDate");
        if (obj instanceof PdfString) return parseTimeZone(((PdfString) obj).getString()).getRawOffset();
        return pendingModTimeZone != null ? pendingModTimeZone.getRawOffset() : TimeZone.getDefault().getRawOffset();
    }

    /** Sets the modification-date time-zone offset in milliseconds.
     * @param offsetMilliseconds signed offset in milliseconds, in whole minutes
     */
    public void setModTimeZone(double offsetMilliseconds) {
        if (!Double.isFinite(offsetMilliseconds) || offsetMilliseconds != Math.rint(offsetMilliseconds)
                || Math.abs(offsetMilliseconds) > 24 * 3600000.0 || offsetMilliseconds % 60000 != 0) {
            throw new IllegalArgumentException("Offset must be a whole number of minutes within 24 hours");
        }
        setModTimeZone(new java.util.SimpleTimeZone((int) offsetMilliseconds, "PDF"));
    }

    /** Sets the offset stored alongside the modification date.
     * If no modification date has been set yet, the offset is applied when it is set.
     * @param timeZone time zone whose raw offset is stored in the PDF date
     */
    public void setModTimeZone(TimeZone timeZone) {
        if (timeZone == null) throw new IllegalArgumentException("Time zone must not be null");
        if (timeZone.getRawOffset() % 60000 != 0) throw new IllegalArgumentException("Offset must be in whole minutes");
        pendingModTimeZone = (TimeZone) timeZone.clone();
        applyModTimeZone(pendingModTimeZone);
    }

    private void applyModTimeZone(TimeZone timeZone) {
        PdfBase value = dict.get("ModDate");
        if (!(value instanceof PdfString)) return;
        String date = ((PdfString) value).getString();
        int prefix = date.startsWith("D:") ? 2 : 0;
        if (date.length() < prefix + 14) return;
        int minutes = timeZone.getRawOffset() / 60000;
        int magnitude = Math.abs(minutes);
        // ISO 32000-1, 7.9.4: append the signed hour and minute offset to the PDF date.
        String suffix = String.format(java.util.Locale.ROOT, "%c%02d'%02d'", minutes < 0 ? '-' : '+', magnitude / 60, magnitude % 60);
        dict.setString("ModDate", date.substring(0, prefix + 14) + suffix);
    }

    /**
     * Returns the underlying PDF dictionary.
     *
     * @return the raw /Info dictionary
     */
    public PdfDictionary getPdfDictionary() {
        return dict;
    }

    /**
     * Clears all standard document information entries from the underlying
     * dictionary.
     * <p>
     * This is a pragmatic Aspose-compatible helper used by facade workflows
     * that need to remove document metadata without replacing the /Info
     * dictionary object itself.
     * </p>
     */
    public void clear() {
        setTitle(null);
        setAuthor(null);
        setSubject(null);
        setKeywords(null);
        setCreator(null);
        setProducer(null);
        setCreationDate(null);
        setModDate(null);
    }

    /**
     * Retrieves a date value from the dictionary.
     * The value is expected to be a PdfString containing a PDF date string.
     *
     * @param key the dictionary key
     * @return the parsed date, or null
     */
    private Date getDateValue(String key) {
        PdfBase obj = dict.get(key);
        if (!(obj instanceof PdfString)) {
            return null;
        }
        LocalDateTime ldt = ((PdfString) obj).getAsDate();
        if (ldt == null) {
            // Some producers write a local day/month/year string instead of
            // the PDF date syntax in ISO 32000-1, 7.9.4. Recover that common
            // form without changing the interpretation of valid PDF dates.
            String text = ((PdfString) obj).getString();
            try {
                java.time.format.DateTimeFormatter formatter = new java.time.format.DateTimeFormatterBuilder()
                        .parseCaseInsensitive().appendPattern("d/M/uuuu h:mm:ss a")
                        .toFormatter(java.util.Locale.ENGLISH)
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT);
                ldt = LocalDateTime.parse(text, formatter);
            } catch (java.time.format.DateTimeParseException ex) {
                try {
                    java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter
                            .ofPattern("d/M/uuuu", java.util.Locale.ENGLISH)
                            .withResolverStyle(java.time.format.ResolverStyle.STRICT);
                    ldt = java.time.LocalDate.parse(text, formatter).atStartOfDay();
                } catch (java.time.format.DateTimeParseException ignored) {
                    return null;
                }
            }
        }
        return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Sets a string value in the dictionary. If value is null, the key is removed.
     *
     * @param key   the dictionary key
     * @param value the string value, or null to remove
     */
    private void setStringValue(String key, String value) {
        if (value == null) {
            dict.set(key, null);
        } else {
            dict.setString(key, value);
        }
    }


    /**
     * Parses the timezone offset from a PDF date string.
     * PDF date format: D:YYYYMMDDHHmmSSOHH'mm' where O is +, -, or Z.
     *
     * @param dateStr the PDF date string
     * @return the parsed timezone, or system default if not parseable
     */
    private TimeZone parseTimeZone(String dateStr) {
        if (dateStr == null) return TimeZone.getDefault();
        // Strip "D:" prefix
        String s = dateStr.startsWith("D:") ? dateStr.substring(2) : dateStr;
        // Timezone offset starts after the basic date/time (14 chars: YYYYMMDDHHmmSS)
        if (s.length() <= 14) return TimeZone.getDefault();
        String tzPart = s.substring(14);
        if (tzPart.startsWith("Z")) {
            return TimeZone.getTimeZone("UTC");
        }
        if (tzPart.startsWith("+") || tzPart.startsWith("-")) {
            // Parse +HH'mm' or -HH'mm'
            String cleaned = tzPart.replace("'", "");
            try {
                int hours = Integer.parseInt(cleaned.substring(1, 3));
                int minutes = cleaned.length() >= 5 ? Integer.parseInt(cleaned.substring(3, 5)) : 0;
                int totalMs = (hours * 60 + minutes) * 60 * 1000;
                if (cleaned.startsWith("-")) totalMs = -totalMs;
                return TimeZone.getTimeZone(ZoneOffset.ofTotalSeconds(totalMs / 1000));
            } catch (Exception e) {
                LOG.fine(() -> "Failed to parse timezone from date string: " + dateStr);
            }
        }
        return TimeZone.getDefault();
    }

    /**
     * Sets a date value in the dictionary as a PDF date string.
     * Format: D:YYYYMMDDHHmmSS
     *
     * @param key  the dictionary key
     * @param date the date, or null to remove
     */
    private void setDateValue(String key, Date date) {
        if (date == null) {
            dict.set(key, null);
            return;
        }
        LocalDateTime ldt = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
        String pdfDate = String.format("D:%04d%02d%02d%02d%02d%02d",
                ldt.getYear(), ldt.getMonthValue(), ldt.getDayOfMonth(),
                ldt.getHour(), ldt.getMinute(), ldt.getSecond());
        dict.setString(key, pdfDate);
    }
}
