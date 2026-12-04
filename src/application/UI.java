package application;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.scene.*;
import javafx.scene.canvas.*;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

// Small helpers every screen uses: background work, tables, labels, message boxes, money, the app icon.
public class UI {

    static final String GREEN = "#1b7a57";

    // ---------- Background work ----------

    // Database work runs on this one background thread, so the window never freezes
    // and jobs run in the order they were started.
    static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "database");
        t.setDaemon(true);
        return t;
    });

    // Runs work in the background with the loading spinner showing,
    // then calls done (or failed) back on the JavaFX thread.
    static <T> void async(String message, Callable<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        Main.busy(message);
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> { Main.done(); done.accept(task.getValue()); });
        task.setOnFailed(e -> { Main.done(); failed.accept(task.getException()); });
        worker.execute(task);
    }

    // ---------- Tables ----------

    static TableView<String[]> table() {
        TableView<String[]> t = new TableView<>();
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPlaceholder(new Label("No records"));
        t.widthProperty().addListener((o, a, w) -> fit(t));
        return t;
    }

    // Sizes each column to its content. If everything fits, the columns share the spare space;
    // if not, the table scrolls sideways instead of squeezing the text.
    static void fit(TableView<String[]> t) {
        double total = 0;
        for (int i = 0; i < t.getColumns().size(); i++) {
            TableColumn<String[], ?> c = t.getColumns().get(i);
            int chars = c.getText().length() + 2;
            int n = 0;
            for (String[] row : t.getItems()) {
                if (n++ > 300) break;
                if (i < row.length && row[i] != null) chars = Math.max(chars, row[i].length());
            }
            double w = Math.min(340, chars * 7.1 + 22);
            c.setPrefWidth(w);
            if (c.isVisible()) total += w;
        }
        t.setColumnResizePolicy(total + 24 > t.getWidth() ? TableView.UNCONSTRAINED_RESIZE_POLICY : TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
    }

    // One table column per database column. Each row is a String[].
    static void columns(TableView<String[]> t, String[] names) {
        t.getColumns().clear();
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TableColumn<String[], String> c = new TableColumn<>(pretty(names[i]));
            c.setCellValueFactory(row -> new SimpleStringProperty(row.getValue()[k]));
            c.setComparator(UI::compare);
            c.setMinWidth(Math.max(60, c.getText().length() * 7.6 + 26));   // never squeeze a heading
            t.getColumns().add(c);
        }
    }

    // Puts a query result in a table
    static void show(TableView<String[]> t, DB.Result r) {
        columns(t, r.columns());
        t.getItems().setAll(r.rows());
        fit(t);
    }

    static final Map<String, String> HEADINGS = Map.of(
        "PatientDetailsID", "Visit ID", "CheckupVisitNumber", "Visit No.", "ConsFees", "Consultation Fee",
        "EmailID", "E-mail", "PhoneNo", "Phone", "ModeOfPayment", "Payment", "BillAmount", "Amount");

    // "BloodGroup" -> "Blood Group", plus a few friendlier names
    static String pretty(String name) {
        return HEADINGS.getOrDefault(name, name.replaceAll("(?<=[a-z])(?=[A-Z])", " "));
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

    // ---------- Text ----------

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

    // ---------- Message boxes ----------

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

    // ---------- Icon ----------

    // Placeholder logo until the real one is ready: a white medical cross on a green rounded square
    static Image icon(int size) {
        Canvas c = new Canvas(size, size);
        GraphicsContext g = c.getGraphicsContext2D();
        g.setFill(Color.web(GREEN));
        g.fillRoundRect(0, 0, size, size, size * 0.42, size * 0.42);
        g.setFill(Color.WHITE);
        double thick = size * 0.2, len = size * 0.58;
        g.fillRect((size - thick) / 2, (size - len) / 2, thick, len);
        g.fillRect((size - len) / 2, (size - thick) / 2, len, thick);
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        return c.snapshot(p, null);
    }

    // The icon next to the app name
    static HBox brand(int iconSize, String style) {
        HBox b = new HBox(10, new ImageView(icon(iconSize)), label("MediConnect", style));
        b.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return b;
    }
}
