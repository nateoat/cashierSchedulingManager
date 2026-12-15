module ia_demo.soccer {
    requires javafx.controls;
    requires transitive javafx.graphics;
    requires java.sql;
    requires java.net.http;
    requires org.apache.poi.poi;
    requires org.apache.poi.ooxml;
    exports soccer;
    exports soccer.model;
    exports soccer.pages;
}
