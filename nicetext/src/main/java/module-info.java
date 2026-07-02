module com.example.nicetext {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;


    opens com.example.nicetext to javafx.fxml;
    exports com.example.nicetext;
}