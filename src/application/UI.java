package application;

import java.math.BigDecimal;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Small helpers every screen uses: tables, labels, message boxes, money format.
public class UI {

    static TableView<String[]> table() {
        TableView<String[]> t = new TableView<>();
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPlaceholder(new Label("No records"));
        return t;
    }

    // One table column per database column. Each row is a String[].
    static void columns(TableView<String[]> t, String[] names) {
        t.getColumns().clear();
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TableColumn<String[], String> c = new TableColumn<>(pretty(names[i]));
            c.setCellValueFactory(row -> new SimpleStringProperty(row.getValue()[k]));
            c.setComparator(UI::compare);
            t.getColumns().add(c);
        }
    }

    // Puts a query result in a table
    static void show(TableView<String[]> t, DB.Result r) {
        columns(t, r.columns());
        t.getItems().setAll(r.rows());
    }

    // "PatientDetailsID" -> "Patient Details ID"
    static String pretty(String name) {
        return name.replaceAll("(?<=[a-z])(?=[A-Z])", " ");
    }

    // Sorts numbers as numbers (so 10 comes after 9) and everything else as text
    static int compare(String a, String b) {
        if (a == null || b == null) return a == null ? (b == null ? 0 : -1) : 1;
        try {
            return new BigDecimal(a).compareTo(new BigDecimal(b));
        } catch (NumberFormatException e) {
            return a.compareToIgnoreCase(b);
        }
    }

    static String money(BigDecimal v) {
        return String.format("$%,.2f", v == null ? BigDecimal.ZERO : v);
    }

    static String money(String v) {
        return money(v == null ? null : new BigDecimal(v));
    }

    static Label label(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }

    // A small grey caption above an input
    static VBox field(String caption, Node input) {
        return new VBox(4, label(caption, "muted"), input);
    }

    // Empty space that stretches
    static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    static void error(String message) {
        alert(Alert.AlertType.ERROR, message).showAndWait();
    }

    static void info(String message) {
        alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }

    static boolean confirm(String message) {
        return alert(Alert.AlertType.CONFIRMATION, message).showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    static Alert alert(Alert.AlertType type, String message) {
        Alert a = new Alert(type, message);
        a.setTitle("MediConnect");
        a.setHeaderText(null);
        if (Main.stage != null && Main.stage.isShowing()) a.initOwner(Main.stage);
        style(a);
        return a;
    }

    // Dialogs are separate windows, so give them the app's stylesheet too
    static void style(Dialog<?> d) {
        if (Main.stage != null && Main.stage.getScene() != null)
            d.getDialogPane().getStylesheets().setAll(Main.stage.getScene().getStylesheets());
    }
}
