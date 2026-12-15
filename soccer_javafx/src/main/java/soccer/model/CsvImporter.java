package soccer.model;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import soccer.model.DB;

public class CsvImporter {

    /** Import from a CSV file on disk. Returns {imported, skipped}. */
    public static int[] importCashiers(File file) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return importFromReader(reader);
        }
    }

    /** Import straight from a Google Sheet's CSV export link. Returns {imported, skipped}. */
    public static int[] importFromUrl(String url) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

        if (response.statusCode() != 200) {
            throw new IOException("Google returned status " + response.statusCode()
                    + ". Check that the sheet is shared as 'Anyone with the link'.");
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            return importFromReader(reader);
        }
    }

    private static int[] importFromReader(BufferedReader reader) throws IOException {
        int imported = 0;
        int skipped = 0;

        String headerLine = reader.readLine();
        if (headerLine == null) return new int[] {0, 0};
        if (headerLine.startsWith("\uFEFF")) headerLine = headerLine.substring(1);

        // Find columns by keyword so the exact question wording doesn't matter
        List<String> headers = splitCsv(headerLine);
        int nameCol = -1, typeCol = -1, hoursCol = -1;
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).toLowerCase();
            if (h.contains("name") && nameCol == -1) nameCol = i;
            else if ((h.contains("minor") || h.contains("adult")) && typeCol == -1) typeCol = i;
            else if (h.contains("hour") && hoursCol == -1) hoursCol = i;
        }
        if (nameCol == -1) throw new IOException("Could not find a Name column.");

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) continue;
            List<String> cols = splitCsv(line);

            String name = get(cols, nameCol).trim();
            boolean isMinor = get(cols, typeCol).toLowerCase().contains("minor");

            double hours;
            try {
                hours = Double.parseDouble(get(cols, hoursCol).trim());
            } catch (NumberFormatException ex) {
                skipped++;
                continue;
            }

            if (name.isEmpty() || DB.cashierExists(name)) {
                skipped++;
                continue;
            }

            DB.insertCashier(name, isMinor, hours);
            imported++;
        }
        return new int[] {imported, skipped};
    }

    private static String get(List<String> cols, int i) {
        return (i >= 0 && i < cols.size()) ? cols.get(i) : "";
    }

    /** Splits one CSV line, respecting "quoted, fields". */
    private static List<String> splitCsv(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        out.add(sb.toString());
        return out;
    }
}