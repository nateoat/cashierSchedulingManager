package soccer.pages;

import java.util.ArrayList;

import static javafx.application.Application.launch;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import soccer.MainFrame;
import soccer.model.Cashier;
import soccer.model.DB;

public class CashierPages {

    public static void showCashierListPage(Stage stage) {
        ArrayList<Cashier> cashiers = DB.loadCashiers();

        GridPane gp = new GridPane();
        gp.setAlignment(Pos.TOP_CENTER);
        gp.setHgap(20);
        gp.setVgap(10);

        String[] headings = {"Id", "Name", "Minor?", "Max Hours"};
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
                new Label(cashier.isMinor() ? "Minor" : "Adult"),
                new Label("" + cashier.getMaxWeeklyHours())
            };
            for (int c = 0; c < cells.length; c++) {
                cells[c].setFont(MainFrame.TABLE_BODY_FONT);
                gp.add(cells[c], c, i + 1);
            }

            Button btModify = new Button("Modify");
            btModify.setOnAction(e -> showCashierForm(stage, cashierId));
            gp.add(btModify, 4, i + 1);

            Button btDelete = new Button("Delete");
            btDelete.setOnAction(e -> {
                DB.deleteCashier(cashierId);
                showCashierListPage(stage);
            });
            gp.add(btDelete, 5, i + 1);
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
        vb.getChildren().addAll(pageTitle, gp, hbox);

        stage.setScene(new Scene(vb));
        stage.show();
    }

    public void start(Stage primaryStage) {
        String formUrl = "https://forms.gle/sDSGPW92vwQsfHBEA";

        Hyperlink formLink = new Hyperlink("Fill out your availability");

        VBox root = new VBox(formLink);
        root.setAlignment(Pos.CENTER);
        
        Scene scene = new Scene(root, 350, 200);
        primaryStage.setTitle("Google Form Link Example");
        primaryStage.setScene(scene);
        primaryStage.show();

        
    }

    public static void main(String[] args) {
        launch(args);
    }

    /** Used for both Add (cashierId = -1) and Modify. */
    public static void showCashierForm(Stage stage, int cashierId) {
        boolean isNew = (cashierId == -1);
        Cashier existing = isNew ? null : DB.loadCashier(cashierId);

        TextField txtName = new TextField(isNew ? "" : existing.getName());
        CheckBox cbMinor = new CheckBox("Minor (under 18)");
        cbMinor.setSelected(!isNew && existing.isMinor());
        TextField txtHours = new TextField(isNew ? "40" : "" + existing.getMaxWeeklyHours());
        Label error = new Label();

        Label lblName = new Label("Name");
        lblName.setFont(MainFrame.TABLE_HEADING_FONT);
        Label lblHours = new Label("Max Weekly Hours");
        lblHours.setFont(MainFrame.TABLE_HEADING_FONT);


        //Add Google Sheet to Doc
        GridPane gp = new GridPane();
        gp.setAlignment(Pos.TOP_CENTER);
        gp.setHgap(20);
        gp.setVgap(10);
        gp.add(lblName, 0, 0);
        gp.add(txtName, 1, 0);
        gp.add(cbMinor, 1, 1);
        gp.add(lblHours, 0, 2);
        gp.add(txtHours, 1, 2);

        Button btSave = new Button(isNew ? "Add" : "Save");
        btSave.setOnAction(e -> {
            double hours;
            try {
                hours = Double.parseDouble(txtHours.getText().trim());
            } catch (NumberFormatException ex) {
                error.setText("Max hours must be a number.");
                return;
            }
            if (txtName.getText().isBlank()) {
                error.setText("Name is required.");
                return;
            }

            if (isNew) {
                DB.insertCashier(txtName.getText().trim(), cbMinor.isSelected(), hours);
            } else {
                existing.setName(txtName.getText().trim());
                existing.setMinor(cbMinor.isSelected());
                existing.setMaxWeeklyHours(hours);
                DB.updateCashier(existing);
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
        vb.getChildren().addAll(pageTitle, gp, error, hbox);

        stage.setScene(new Scene(vb));
        stage.show();
    }

    private Object getHostServices() {
        throw new UnsupportedOperationException("Not supported yet.");
    }
}