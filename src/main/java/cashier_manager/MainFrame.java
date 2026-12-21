package cashier_manager;

import java.io.File;

import cashier_manager.model.CsvImporter;
import cashier_manager.model.DB;
import cashier_manager.pages.CashierPages;
import cashier_manager.pages.SchedulePage;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public class MainFrame extends Application {
    public static final Font PAGE_HEADING_FONT = new Font("Arial Bold", 28);
    public static final Font TABLE_HEADING_FONT = new Font("Arial Bold", 18);
    public static final Font TABLE_BODY_FONT = new Font("Arial", 16);

    // Your Google Form response sheet, as a CSV download link (sheet must be shared "Anyone with the link").
    public static final String SHEET_CSV_URL =
        "https://docs.google.com/spreadsheets/d/18uzBrtpUvvJPgNdBrqYvR4elio5wUAzSSH6z5zdhIi0/export?format=csv";

    public static void main(String[] args) {
        launch(args);
    }

    public void start(Stage primaryStage) {
        loadMenu(primaryStage);
        if (!DB.isConnected()) {
            new Alert(Alert.AlertType.ERROR,
                "Could not connect to the database.\nCheck config.properties (it must be in the project folder) "
                + "and look at the console for the error.").show();
        }
    }

    public static void loadMenu(Stage stage) {
        Button btCashiers = new Button("Manage Cashiers");
        Button btSchedule = new Button("Generate Schedule");
        Button btImport = new Button("Import CSV");
        Button btImportSheet = new Button("Import from Google Sheet");

        btCashiers.setOnAction(e -> CashierPages.showCashierListPage(stage));
        btSchedule.setOnAction(e -> new SchedulePage(stage).show());
        btImport.setOnAction(e -> importCsvFile(stage));
        btImportSheet.setOnAction(e -> importFromSheet());

        GridPane gp = new GridPane();
        gp.setAlignment(Pos.TOP_CENTER);
        gp.add(btCashiers, 0, 1);
        gp.add(btSchedule, 1, 1);
        gp.add(btImport, 2, 1);
        gp.add(btImportSheet, 3, 1);
        gp.setHgap(10);
        gp.setVgap(10);

        Label pageTitle = new Label("Cashier Scheduling Manager");
        pageTitle.setFont(MainFrame.PAGE_HEADING_FONT);
        pageTitle.setPadding(new Insets(0, 0, 30, 0));

        VBox vb = new VBox();
        vb.setAlignment(Pos.TOP_CENTER);
        vb.setPadding(new Insets(20));
        vb.getChildren().addAll(pageTitle, gp);

        stage.setScene(new Scene(vb));
        stage.setTitle("Cashier Scheduling Manager");
        stage.setWidth(900);
        stage.setHeight(600);
        stage.show();
    }

    private static void importCsvFile(Stage stage) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose the Google Form .csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = fc.showOpenDialog(stage);
        if (file == null) return;
        try {
            showResult(CsvImporter.importCashiers(file));
        } catch (Exception ex) {
            new Alert(Alert.AlertType.ERROR, "Import failed: " + ex.getMessage()).showAndWait();
        }
    }

    private static void importFromSheet() {
        try {
            showResult(CsvImporter.importFromUrl(SHEET_CSV_URL));
        } catch (Exception ex) {
            new Alert(Alert.AlertType.ERROR, "Import failed: " + ex.getMessage()).showAndWait();
        }
    }

    private static void showResult(int[] result) {
        new Alert(Alert.AlertType.INFORMATION,
            "Imported: " + result[0] + "\nSkipped: " + result[1]).showAndWait();
    }
}