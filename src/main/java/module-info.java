module ia_demo.cashier_manager {
    requires javafx.controls;
    requires transitive javafx.graphics;
    requires java.sql;
    requires java.net.http;
    requires org.apache.poi.poi;
    requires org.apache.poi.ooxml;
    exports cashier_manager;
    exports cashier_manager.model;
    exports cashier_manager.pages;
}
