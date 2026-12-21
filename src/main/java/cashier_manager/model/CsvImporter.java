package cashier_manager.model;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Imports the Google Form responses. Columns are found by keyword so it works with
 * the IA sample CSV (Age Group + Max Weekly Hours) and with the real form
 * (Email, Full Name, Phone, Age, [Sunday] ... [Saturday]).
 */
public class CsvImporter {

    /** One valid row from the CSV. */
    public static class Row {
        public String name, email, phone;
        public boolean isMinor;
        public double maxHours;
        public Set<String> availability = new HashSet<>();   // "Day|label"
    }

    public static class ParseResult {
        public List<Row> rows = new ArrayList<>();
        public int skipped = 0;
    }

    private static final Pattern DAY_PATTERN =
        Pattern.compile("\\b(sun|mon|tue|wed|thu|fri|sat)[a-z]*\\b", Pattern.CASE_INSENSITIVE);

    /** Import from a CSV file on disk. Returns {imported, skipped}. */
    public static int[] importCashiers(File file) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return save(parse(reader));
        }
    }

    /** Import from a Google Sheet's CSV export link. */
    public static int[] importFromUrl(String url) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            throw new IOException("Google returned status " + response.statusCode()
                    + ". Check that the sheet is shared as 'Anyone with the link'.");
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            return save(parse(reader));
        }
    }

    /** Saves parsed rows to the database (Query 5 + availability). Returns {imported, skipped}. */
    private static int[] save(ParseResult pr) {
        int imported = 0, skipped = pr.skipped;
        for (Row r : pr.rows) {
            int id = DB.upsertCashier(r.name, r.email, r.phone, r.isMinor, r.maxHours);
            if (id == -1) { skipped++; continue; }
            DB.replaceAvailability(id, r.availability);   // newest submission replaces the old one
            imported++;
        }
        return new int[] {imported, skipped};
    }

    /** Pure parsing (no database), so it can be tested on its own. */
    public static ParseResult parse(Reader reader) throws IOException {
        ParseResult result = new ParseResult();
        List<List<String>> records = readRecords(reader);
        if (records.isEmpty()) return result;

        List<String> headers = records.get(0);
        if (!headers.isEmpty() && headers.get(0).startsWith("\uFEFF"))
            headers.set(0, headers.get(0).substring(1));

        int nameCol = -1, emailCol = -1, phoneCol = -1, ageCol = -1, hoursCol = -1;
        String[] dayOfCol = new String[headers.size()];

        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).trim().toLowerCase();
            Matcher m = DAY_PATTERN.matcher(h);
            if (m.find()) {
                String d = m.group(1);
                dayOfCol[i] = Character.toUpperCase(d.charAt(0)) + d.substring(1);
            } else if (h.contains("name") && nameCol == -1) nameCol = i;
            else if (h.equals("email") || (h.contains("mail") && emailCol == -1)) {
                if (emailCol == -1 || h.equals("email")) emailCol = i;
            }
            else if (h.contains("phone") && phoneCol == -1) phoneCol = i;
            else if ((h.equals("age") || h.contains("age group") || h.contains("minor")) && ageCol == -1) ageCol = i;
            else if (h.contains("hour") && hoursCol == -1) hoursCol = i;
        }
        if (nameCol == -1) throw new IOException("Could not find a Name column.");
        if (emailCol == -1) throw new IOException("Could not find an Email column.");

        for (int r = 1; r < records.size(); r++) {
            List<String> cols = records.get(r);
            String name = get(cols, nameCol).trim();
            String email = get(cols, emailCol).trim();

            if (name.isEmpty() || !email.contains("@")) { result.skipped++; continue; }

            String ageText = get(cols, ageCol).trim().toLowerCase();
            boolean isMinor;
            if (ageText.contains("minor")) isMinor = true;
            else if (ageText.contains("adult")) isMinor = false;
            else {
                Matcher m = Pattern.compile("\\d+").matcher(ageText);
                isMinor = m.find() && Integer.parseInt(m.group()) < 18;   // blank = adult
            }

            double maxHours;
            String hoursText = get(cols, hoursCol).trim();
            if (hoursText.isEmpty()) {
                maxHours = isMinor ? 20 : 40;          // form has no hours question: sensible default
            } else {
                try { maxHours = Double.parseDouble(hoursText); }
                catch (NumberFormatException ex) { result.skipped++; continue; }
                if (maxHours <= 0) { result.skipped++; continue; }
            }

            Row row = new Row();
            row.name = name;
            row.email = email;
            row.phone = get(cols, phoneCol).trim();
            row.isMinor = isMinor;
            row.maxHours = maxHours;

            for (int i = 0; i < dayOfCol.length; i++) {
                if (dayOfCol[i] == null) continue;
                for (String label : get(cols, i).split(",")) {
                    ShiftSlot slot = ShiftSlot.byLabel(label.trim());
                    if (slot != null) row.availability.add(Scheduler.availKey(dayOfCol[i], slot.label));
                }
            }
            result.rows.add(row);
        }
        return result;
    }

    private static String get(List<String> cols, int i) {
        return (i >= 0 && i < cols.size()) ? cols.get(i) : "";
    }

    /** Reads whole CSV into records, respecting "quoted, fields" and quotes that span lines. */
    private static List<List<String>> readRecords(Reader reader) throws IOException {
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        boolean anything = false;
        int ch;
        int next = -2;
        while (true) {
            ch = (next != -2) ? next : reader.read();
            next = -2;
            if (ch == -1) break;
            anything = true;
            if (inQuotes) {
                if (ch == '"') {
                    int peek = reader.read();
                    if (peek == '"') sb.append('"');
                    else { inQuotes = false; next = peek; }
                } else sb.append((char) ch);
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                current.add(sb.toString()); sb.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                int peek = reader.read();
                if (!(ch == '\r' && peek == '\n')) next = peek;
                current.add(sb.toString()); sb.setLength(0);
                if (!(current.size() == 1 && current.get(0).isBlank())) records.add(current);
                current = new ArrayList<>();
                anything = false;
            } else sb.append((char) ch);
        }
        if (anything) {
            current.add(sb.toString());
            if (!(current.size() == 1 && current.get(0).isBlank())) records.add(current);
        }
        return records;
    }
}