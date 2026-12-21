package cashier_manager.model;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;

/** Writes the finalized schedule + paid hours + pay to a real .xlsx file (Apache POI). */
public class ExcelExporter {

    public static void exportSchedule(File file, Schedule sched, List<Cashier> cashiers) throws Exception {
        if (!file.getName().toLowerCase().endsWith(".xlsx")) {
            file = new File(file.getPath() + ".xlsx");
        }

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("Schedule");

            Font bold = wb.createFont();
            bold.setBold(true);
            CellStyle headStyle = wb.createCellStyle();
            headStyle.setFont(bold);
            CellStyle money = wb.createCellStyle();
            DataFormat fmt = wb.createDataFormat();
            money.setDataFormat(fmt.getFormat("$#,##0.00"));

            String[] heads = {"Cashier", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun",
                              "Paid hours", "Gross pay", "Net pay"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < heads.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(heads[i]);
                cell.setCellStyle(headStyle);
            }

            int r = 1;
            for (Cashier c : cashiers) {
                double paid = sched.paidHours(c);
                if (paid == 0) continue;               // only cashiers who work this week

                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(c.getName());
                for (int d = 0; d < Schedule.DAYS.length; d++) {
                    ShiftSlot s = sched.slotOn(c, Schedule.DAYS[d]);
                    row.createCell(d + 1).setCellValue(s == null ? "-" : s.label);
                }
                row.createCell(8).setCellValue(paid);

                BigDecimal gross = Scheduler.grossPay(c, paid);
                BigDecimal net = Scheduler.netPay(c, paid);
                Cell g = row.createCell(9);
                g.setCellValue(gross.doubleValue());
                g.setCellStyle(money);
                Cell n = row.createCell(10);
                n.setCellValue(net.doubleValue());
                n.setCellStyle(money);
            }
            for (int i = 0; i < heads.length; i++) sheet.autoSizeColumn(i);

            try (FileOutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        }
    }
}