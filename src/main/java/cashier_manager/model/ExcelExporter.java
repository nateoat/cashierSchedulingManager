package cashier_manager.model;


import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import soccer.model.Cashier;

public class ExcelExporter {

    /** Writes the cashier list to a .csv file that opens directly in Excel. */
    public static void exportCashiers(File file, List<Cashier> cashiers) throws Exception {
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getPath() + ".csv");
        }

        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8)) {
            out.println("Id,Name,Type,Max Weekly Hours");
            for (Cashier c : cashiers) {
                String name = "\"" + c.getName().replace("\"", "\"\"") + "\"";
                out.println(c.getCashierId() + "," + name + ","
                        + (c.isMinor() ? "Minor" : "Adult") + "," + c.getMaxWeeklyHours());
            }
        }
    }
}