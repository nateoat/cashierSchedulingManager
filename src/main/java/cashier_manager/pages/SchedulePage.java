package cashier_manager.pages;

import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import cashier_manager.MainFrame;
import cashier_manager.model.Cashier;
import cashier_manager.model.DB;
import cashier_manager.model.ExcelExporter;
import cashier_manager.model.Schedule;
import cashier_manager.model.Scheduler;
import cashier_manager.model.ShiftSlot;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/** The Manager View: weekly grid, alerts panel, and the buttons from the IA. */
public class SchedulePage {
    private final Stage stage;
    private final Schedule schedule = new Schedule();
    private List<Cashier> cashiers = new ArrayList<>();
    private Map<Integer, Cashier> byId = new HashMap<>();
    private Map<Integer, Set<String>> avail = new HashMap<>();

    private LocalDate weekStart;
    private int weekId = -1;
    private boolean finalized = false;

    private String selDay = null;
    private ShiftSlot selSlot = null;

    // first pick of a swap
    private Cashier swapCashier = null;
    private String swapDay = null;
    private ShiftSlot swapSlot = null;

    private final GridPane grid = new GridPane();
    private final ListView<Cashier> cellList = new ListView<>();
    private final ComboBox<Cashier> cbAll = new ComboBox<>();
    private final ListView<String> alertList = new ListView<>();
    private final Label lblStatus = new Label();
    private final Label lblSelected = new Label("No shift selected");
    private final DatePicker datePicker = new DatePicker();

    private Button btGenerate, btAdd, btRemove, btSwap, btFinalize, btExport, btCallOut, btMenu;

    public SchedulePage(Stage stage) { this.stage = stage; }

    public void show() {
        Label title = new Label("Weekly Schedule");
        title.setFont(MainFrame.PAGE_HEADING_FONT);

        datePicker.setOnAction(e -> {
            if (datePicker.getValue() != null) loadWeek(datePicker.getValue());
        });

        btGenerate = new Button("Generate Schedule");
        btFinalize = new Button("Finalize");
        btExport = new Button("Export to Excel");
        btMenu = new Button("Main Menu");
        btGenerate.setOnAction(e -> generate());
        btFinalize.setOnAction(e -> finalizeWeek());
        btExport.setOnAction(e -> export());
        btMenu.setOnAction(e -> MainFrame.loadMenu(stage));

        HBox top = new HBox(10, new Label("Week of:"), datePicker, btGenerate, btFinalize, btExport, btMenu);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(10, 0, 10, 0));

        grid.setHgap(4);
        grid.setVgap(4);

        cellList.setPrefHeight(110);
        cbAll.setPromptText("Choose cashier to add");
        cbAll.setMaxWidth(Double.MAX_VALUE);

        btAdd = new Button("Add Cashier");
        btRemove = new Button("Remove Cashier");
        btSwap = new Button("Swap");
        btCallOut = new Button("Call-Out");
        btAdd.setOnAction(e -> addCashier());
        btRemove.setOnAction(e -> removeCashier());
        btSwap.setOnAction(e -> swap());
        btCallOut.setOnAction(e -> callOut());

        Label alertsTitle = new Label("Alerts");
        alertsTitle.setFont(MainFrame.TABLE_HEADING_FONT);
        alertList.setPrefHeight(250);

        VBox right = new VBox(8, lblSelected, new Label("Cashiers in this shift:"), cellList,
                new Label("Add a cashier:"), cbAll,
                new HBox(8, btAdd, btRemove), new HBox(8, btSwap, btCallOut),
                alertsTitle, alertList);
        right.setPadding(new Insets(0, 0, 0, 15));
        right.setPrefWidth(300);

        lblStatus.setPadding(new Insets(8, 0, 0, 0));

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(15));
        root.setTop(new VBox(title, top));
        root.setCenter(grid);
        root.setRight(right);
        root.setBottom(lblStatus);

        stage.setScene(new Scene(root));
        stage.setWidth(1300);
        stage.setHeight(780);
        stage.show();

        loadWeek(LocalDate.now());
    }

    // ---------------------------------------------------------------- loading

    private void loadWeek(LocalDate any) {
        weekStart = any.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (!weekStart.equals(datePicker.getValue())) datePicker.setValue(weekStart);

        cashiers = DB.loadCashiers();
        byId = new HashMap<>();
        for (Cashier c : cashiers) byId.put(c.getCashierId(), c);
        avail = DB.loadAvailability();
        cbAll.getItems().setAll(cashiers);

        weekId = DB.getOrCreateWeek(weekStart);
        finalized = DB.isFinal(weekId);
        schedule.clear();
        DB.loadAssignments(weekId, schedule, byId);

        selDay = null; selSlot = null; swapCashier = null;
        refresh();
        setStatus(weekId == -1 ? "Database problem: could not open this week." : "Loaded week of " + weekStart
                + (finalized ? " (FINAL, locked)" : " (DRAFT)"));
    }

    private void setStatus(String s) { lblStatus.setText(s); }

    private void info(String msg) { new Alert(Alert.AlertType.INFORMATION, msg).showAndWait(); }

    private void warn(String msg) { new Alert(Alert.AlertType.WARNING, msg).showAndWait(); }

    // ---------------------------------------------------------------- drawing

    private void refresh() {
        grid.getChildren().clear();

        for (int d = 0; d < Schedule.DAYS.length; d++) {
            Label h = new Label(Schedule.DAYS[d] + " " + weekStart.plusDays(d).getMonthValue() + "/"
                    + weekStart.plusDays(d).getDayOfMonth());
            h.setFont(MainFrame.TABLE_HEADING_FONT);
            grid.add(h, d + 1, 0);
        }

        for (int r = 0; r < ShiftSlot.ALL.size(); r++) {
            ShiftSlot slot = ShiftSlot.ALL.get(r);
            Label sl = new Label(slot.label);
            sl.setFont(MainFrame.TABLE_HEADING_FONT);
            grid.add(sl, 0, r + 1);

            for (int d = 0; d < Schedule.DAYS.length; d++) {
                final String day = Schedule.DAYS[d];
                List<Cashier> in = schedule.get(day, slot);

                StringBuilder sb = new StringBuilder();
                for (Cashier c : in) sb.append(c.getName()).append("\n");
                Button cell = new Button(in.isEmpty() ? "(empty)" : sb.toString().trim());
                cell.setPrefSize(135, 85);
                cell.setWrapText(true);

                String style = "-fx-font-size: 11px;";
                if (Scheduler.cellHasAlert(schedule, day, slot)) style += "-fx-background-color: #ffd0d0;";
                if (day.equals(selDay) && slot == selSlot) style += "-fx-border-color: blue; -fx-border-width: 3;";
                cell.setStyle(style);

                cell.setOnAction(e -> {
                    selDay = day; selSlot = slot;
                    refresh();
                });
                grid.add(cell, d + 1, r + 1);
            }
        }

        if (selDay == null) {
            lblSelected.setText("No shift selected");
            cellList.getItems().clear();
        } else {
            lblSelected.setText("Selected: " + selDay + " " + selSlot.label);
            cellList.getItems().setAll(schedule.get(selDay, selSlot));
        }

        List<String> alerts = new ArrayList<>(Scheduler.alerts(schedule));
        alerts.addAll(DB.hourViolations(weekId));
        alertList.getItems().setAll(alerts);

        boolean edit = !finalized;
        btGenerate.setDisable(!edit);
        btAdd.setDisable(!edit);
        btRemove.setDisable(!edit);
        btSwap.setDisable(!edit);
        btFinalize.setDisable(!edit);
    }

    private void save() { DB.saveAssignments(weekId, schedule); }

    // ---------------------------------------------------------------- buttons

    private void generate() {
        if (cashiers.isEmpty()) { warn("No cashiers in the database. Import the CSV first."); return; }
        if (avail.isEmpty()) { warn("No availability in the database. Import the CSV first."); return; }
        DB.clearWeek(weekId);
        List<String> alerts = Scheduler.generate(cashiers, avail, schedule);
        save();
        selDay = null; selSlot = null; swapCashier = null;
        refresh();
        setStatus("Schedule generated. " + alerts.size() + " alert(s).");
    }

    private void addCashier() {
        if (selDay == null) { warn("Click a shift in the grid first."); return; }
        Cashier c = cbAll.getValue();
        if (c == null) { warn("Choose a cashier to add."); return; }

        String problem = Scheduler.canAssign(c, selDay, selSlot, schedule, avail, false);
        if (problem != null) { warn("Cannot add: " + problem); return; }

        schedule.add(selDay, selSlot, c);
        save();
        refresh();
        setStatus("Added " + c.getName() + " to " + selDay + " " + selSlot.label);
    }

    private void removeCashier() {
        if (selDay == null) { warn("Click a shift in the grid first."); return; }
        Cashier c = cellList.getSelectionModel().getSelectedItem();
        if (c == null) { warn("Select the cashier to remove from the list."); return; }

        schedule.remove(selDay, selSlot, c);
        save();
        refresh();
        setStatus("Removed " + c.getName() + " from " + selDay + " " + selSlot.label);
    }

    /** Two clicks: first picks cashier A (in a shift), second picks cashier B (in another shift). */
    private void swap() {
        if (selDay == null) { warn("Click a shift in the grid first."); return; }
        Cashier c = cellList.getSelectionModel().getSelectedItem();
        if (c == null) { warn("Select a cashier in the list."); return; }

        if (swapCashier == null) {
            swapCashier = c; swapDay = selDay; swapSlot = selSlot;
            setStatus("Swap: picked " + c.getName() + " (" + swapDay + " " + swapSlot.label
                    + "). Now pick the other cashier and click Swap again.");
            return;
        }

        Cashier a = swapCashier, b = c;
        String dayA = swapDay, dayB = selDay;
        ShiftSlot slotA = swapSlot, slotB = selSlot;
        swapCashier = null;

        if (a.equals(b) || (dayA.equals(dayB) && slotA == slotB)) {
            warn("Pick two different cashiers in two different shifts.");
            return;
        }

        // try the swap, check every rule, undo if it fails
        schedule.remove(dayA, slotA, a);
        schedule.remove(dayB, slotB, b);
        String p1 = Scheduler.canAssign(a, dayB, slotB, schedule, avail, false);
        String p2 = Scheduler.canAssign(b, dayA, slotA, schedule, avail, false);
        if (p1 != null || p2 != null) {
            schedule.add(dayA, slotA, a);
            schedule.add(dayB, slotB, b);
            warn("Swap refused: " + (p1 != null ? p1 : p2));
            refresh();
            return;
        }
        schedule.add(dayB, slotB, a);
        schedule.add(dayA, slotA, b);
        save();
        refresh();
        setStatus("Swapped " + a.getName() + " and " + b.getName());
    }

    private void finalizeWeek() {
        List<String> alerts = Scheduler.alerts(schedule);
        if (!alerts.isEmpty()) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                alerts.size() + " alert(s) remain. Finalize anyway?", ButtonType.YES, ButtonType.NO);
            Optional<ButtonType> res = confirm.showAndWait();
            if (res.isEmpty() || res.get() != ButtonType.YES) return;
        }
        save();
        DB.setFinal(weekId);
        finalized = true;
        refresh();
        setStatus("Week finalized and locked.");
    }

    private void export() {
        if (!finalized) { warn("Finalize the week before exporting."); return; }
        FileChooser fc = new FileChooser();
        fc.setTitle("Save schedule as Excel");
        fc.setInitialFileName("schedule_" + weekStart + ".xlsx");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel files", "*.xlsx"));
        File file = fc.showSaveDialog(stage);
        if (file == null) return;
        try {
            ExcelExporter.exportSchedule(file, schedule, cashiers);
            info("Exported to " + file.getName());
        } catch (Exception ex) {
            ex.printStackTrace();
            warn("Export failed: " + ex.getMessage());
        }
    }

    // ---------------------------------------------------------------- call-out extension

    private void callOut() {
        if (selDay == null) { warn("Click a shift in the grid first."); return; }
        Cashier caller = cellList.getSelectionModel().getSelectedItem();
        if (caller == null) { warn("Select the cashier who is calling out."); return; }

        TextField txtReason = new TextField();
        TextField txtTime = new TextField();
        txtTime.setPromptText("blank = right now, or yyyy-MM-dd HH:mm");
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Call-Out");
        dlg.setHeaderText(caller.getName() + " calling out of " + selDay + " " + selSlot.label);
        VBox box = new VBox(8, new Label("Reason:"), txtReason, new Label("Time of call-out:"), txtTime);
        box.setPadding(new Insets(10));
        dlg.getDialogPane().setContent(box);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = dlg.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        LocalDateTime now;
        try {
            now = txtTime.getText().isBlank() ? LocalDateTime.now()
                    : LocalDateTime.parse(txtTime.getText().trim().replace(' ', 'T'));
        } catch (Exception ex) {
            warn("Time must look like 2026-12-07 05:00");
            return;
        }

        // 5 hour notice rule
        int dayIndex = List.of(Schedule.DAYS).indexOf(selDay);
        LocalDateTime shiftStart = weekStart.plusDays(dayIndex).atTime(selSlot.start);
        if (shiftStart.minusHours(5).isBefore(now)) {
            warn("Rejected: call-outs need 5 hours notice.");
            return;
        }

        String day = selDay;
        ShiftSlot slot = selSlot;

        save();                                   // make sure the assignment row exists
        int assignmentId = DB.findAssignmentId(weekId, caller.getCashierId(), day, slot.slotId);
        if (assignmentId == -1) { warn("Could not find that assignment in the database."); return; }
        DB.markCalledOut(assignmentId);
        int calloutId = DB.insertCallOut(assignmentId, txtReason.getText(), now);
        schedule.remove(day, slot, caller);

        List<Cashier> candidates = DB.findEligible(weekId, day, slot.slotId, slot.paidHours, caller.getCashierId());
        String result = "No replacement found: alert the manager.";
        for (Cashier c : candidates) {
            // stands in for the email + reply: the manager records what the cashier answered
            Alert ask = new Alert(Alert.AlertType.CONFIRMATION,
                "Email sent to " + c.getName() + " (" + c.getEmail() + "):\n\"Can you cover "
                + day + " " + slot.label + "?\"\n\nDid they reply YES?", ButtonType.YES, ButtonType.NO);
            Optional<ButtonType> reply = ask.showAndWait();
            if (reply.isPresent() && reply.get() == ButtonType.YES) {
                schedule.add(day, slot, c);
                DB.saveAssignments(weekId, schedule);
                DB.setReplacement(calloutId, c.getCashierId());
                result = "Covered by " + c.getName();
                break;
            }
        }
        DB.saveAssignments(weekId, schedule);
        refresh();
        setStatus(result);
        info(result);
    }
}