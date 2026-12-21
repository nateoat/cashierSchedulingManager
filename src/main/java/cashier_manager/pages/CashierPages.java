package cashier_manager.pages;

import java.util.ArrayList;

import cashier_manager.MainFrame;
import cashier_manager.model.Cashier;
import cashier_manager.model.DB;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class CashierPages {

    public static void showCashierListPage(Stage stage) {
        ArrayList<Cashier> cashiers = DB.loadCashiers();

        GridPane gp = new GridPane();
        gp.setAlignment(Pos.TOP_CENTER);
        gp.setHgap(20);
        gp.setVgap(10);

        String[] headings = {"Id", "Name", "Email", "Phone", "Minor?", "Max Hours", "Wage"};
        for (int c = 0; c < headings.length; c++) {
            Label h = new Label(headings[c]);
            h.setFont(MainFrame.TABLE_HEADING_FONT);
            gp.add(h, c, 0);
        }

        for (int i = 0; i < cashiers.size(); i++) {
            Cashier cashier = cashiers.get(i);
            final int cashierId = cashier.getCashierId();

            Label[] cells = {
                new Label("" + cashierId),
                new Label(cashier.getName()),
                new Label(cashier.getEmail() == null ? "" : cashier.getEmail()),
                new Label(cashier.getPhone() == null ? "" : cashier.getPhone()),
                new Label(cashier.isMinor() ? "Minor" : "Adult"),
                new Label("" + cashier.getMaxWeeklyHours()),
                new Label(String.format("$%.2f", cashier.getHourlyWage()))
            };
            for (int c = 0; c < cells.length; c++) {
                cells[c].setFont(MainFrame.TABLE_BODY_FONT);
                gp.add(cells[c], c, i + 1);
            }

            Button btModify = new Button("Modify");
            btModify.setOnAction(e -> showCashierForm(stage, cashierId));
            gp.add(btModify, 7, i + 1);

            Button btDelete = new Button("Delete");
            btDelete.setOnAction(e -> {
                DB.deleteCashier(cashierId);
                showCashierListPage(stage);
            });
            gp.add(btDelete, 8, i + 1);
        }

        Button btAdd = new Button("Add New Cashier");
        btAdd.setOnAction(e -> showCashierForm(stage, -1));

        Button btMainMenu = new Button("Main Menu");
        btMainMenu.setOnAction(e -> MainFrame.loadMenu(stage));

        HBox hbox = new HBox(10, btAdd, btMainMenu);
        hbox.setPadding(new Insets(30, 0, 0, 0));
        hbox.setAlignment(Pos.TOP_CENTER);

        Label pageTitle = new Label("Cashiers");
        pageTitle.setFont(MainFrame.PAGE_HEADING_FONT);
        pageTitle.setPadding(new Insets(0, 0, 30, 0));

        VBox vb = new VBox();
        vb.setAlignment(Pos.TOP_CENTER);
        vb.setPadding(new Insets(20));
        vb.getChildren().addAll(pageTitle, gp, hbox);

        ScrollPane sp = new ScrollPane(vb);
        sp.setFitToWidth(true);
        stage.setScene(new Scene(sp));
        stage.show();
    }

    /** Used for both Add (cashierId = -1) and Modify. */
    public static void showCashierForm(Stage stage, int cashierId) {
        boolean isNew = (cashierId == -1);
        Cashier existing = isNew ? null : DB.loadCashier(cashierId);

        TextField txtName = new TextField(isNew ? "" : existing.getName());
        TextField txtEmail = new TextField(isNew || existing.getEmail() == null ? "" : existing.getEmail());
        TextField txtPhone = new TextField(isNew || existing.getPhone() == null ? "" : existing.getPhone());
        CheckBox cbMinor = new CheckBox("Minor (under 18)");
        cbMinor.setSelected(!isNew && existing.isMinor());
        TextField txtHours = new TextField(isNew ? "40" : "" + existing.getMaxWeeklyHours());
        TextField txtWage = new TextField(isNew ? "15.00" : "" + existing.getHourlyWage());
        Label error = new Label();

        GridPane gp = new GridPane();
        gp.setAlignment(Pos.TOP_CENTER);
        gp.setHgap(20);
        gp.setVgap(10);
        String[] labels = {"Name", "Email", "Phone", "", "Max Weekly Hours", "Hourly Wage"};
        for (int i = 0; i < labels.length; i++) {
            Label l = new Label(labels[i]);
            l.setFont(MainFrame.TABLE_HEADING_FONT);
            gp.add(l, 0, i);
        }
        gp.add(txtName, 1, 0);
        gp.add(txtEmail, 1, 1);
        gp.add(txtPhone, 1, 2);
        gp.add(cbMinor, 1, 3);
        gp.add(txtHours, 1, 4);
        gp.add(txtWage, 1, 5);

        Button btSave = new Button(isNew ? "Add" : "Save");
        btSave.setOnAction(e -> {
            double hours, wage;
            try {
                hours = Double.parseDouble(txtHours.getText().trim());
                wage = Double.parseDouble(txtWage.getText().trim());
            } catch (NumberFormatException ex) {
                error.setText("Max hours and wage must be numbers.");
                return;
            }
            if (txtName.getText().isBlank()) {
                error.setText("Name is required.");
                return;
            }
            if (hours <= 0) {
                error.setText("Max hours must be above 0.");
                return;
            }

            boolean ok;
            if (isNew) {
                ok = DB.insertCashier(txtName.getText().trim(), txtEmail.getText(), txtPhone.getText().trim(),
                        cbMinor.isSelected(), hours, wage);
            } else {
                existing.setName(txtName.getText().trim());
                existing.setEmail(txtEmail.getText());
                existing.setPhone(txtPhone.getText().trim());
                existing.setMinor(cbMinor.isSelected());
                existing.setMaxWeeklyHours(hours);
                existing.setHourlyWage(wage);
                ok = DB.updateCashier(existing);
            }
            if (!ok) {
                error.setText("Could not save (is that email already used?).");
                return;
            }
            showCashierListPage(stage);
        });

        Button btCancel = new Button("Cancel");
        btCancel.setOnAction(e -> showCashierListPage(stage));

        HBox hbox = new HBox(10, btSave, btCancel);
        hbox.setPadding(new Insets(30, 0, 0, 0));
        hbox.setAlignment(Pos.TOP_CENTER);

        Label pageTitle = new Label(isNew ? "Add Cashier" : "Modify Cashier");
        pageTitle.setFont(MainFrame.PAGE_HEADING_FONT);
        pageTitle.setPadding(new Insets(0, 0, 30, 0));

        VBox vb = new VBox();
        vb.setAlignment(Pos.TOP_CENTER);
        vb.setPadding(new Insets(20));
        vb.getChildren().addAll(pageTitle, gp, error, hbox);

        stage.setScene(new Scene(vb));
        stage.show();
    }
}