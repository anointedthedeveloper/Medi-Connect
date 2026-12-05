package application;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.canvas.*;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.scene.paint.*;

// Small helpers every screen uses: background work, icons, cards, tables, labels, message boxes, money.
public class UI {

    static final String TEAL = "#177e89";

    // ---------- Settings kept on this computer (Windows registry, per user) ----------

    static final java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(UI.class);

    static boolean dark() { return prefs.getBoolean("dark", false); }
    static boolean calm() { return prefs.getBoolean("reduceMotion", false); }     // fewer animations

    // Light or dark: the stylesheet swaps every colour when the root has the "dark" style class
    static void setDark(boolean on) {
        if (Main.root.getCenter() instanceof StackPane frame) Motion.crossfade(frame);
        prefs.putBoolean("dark", on);
        theme(Main.root);
        Main.themeButton();
        Main.windowButtons();
    }

    static void theme(Parent root) {
        root.getStyleClass().remove("dark");
        if (dark()) root.getStyleClass().add("dark");
    }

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
        run(message, 0, work, done, failed);
    }

    // The first load of a page: no spinner, because the page shows grey skeleton shapes instead.
    // They stay at least a moment, so the page settles in rather than flickering.
    static <T> void load(Callable<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        run(null, calm() ? 0 : 450, work, done, failed);
    }

    static <T> void run(String message, long atLeast, Callable<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        Main.busy(message);
        long start = System.currentTimeMillis();
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                T value = work.call();
                long wait = atLeast - (System.currentTimeMillis() - start);
                if (wait > 0) Thread.sleep(wait);
                return value;
            }
        };
        task.setOnSucceeded(e -> { Main.done(message == null); done.accept(task.getValue()); });
        task.setOnFailed(e -> { Main.done(message == null); failed.accept(task.getException()); });
        worker.execute(task);
    }

    // ---------- Icons (Material Design icon shapes, 24 x 24) ----------

    static final Map<String, String> ICONS = Map.ofEntries(
        Map.entry("home", "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"),
        Map.entry("doctor", "M19 3H5c-1.1 0-1.99.9-1.99 2L3 19c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-1 11h-4v4h-4v-4H6v-4h4V6h4v4h4v4z"),
        Map.entry("patients", "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z"),
        Map.entry("visits", "M19 3h-1V1h-2v2H8V1H6v2H5c-1.11 0-1.99.9-1.99 2L3 19c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V8h14v11zM7 10h5v5H7z"),
        Map.entry("billing", "M18 17H6v-2h12v2zm0-4H6v-2h12v2zm0-4H6V7h12v2zM3 22l1.5-1.5L6 22l1.5-1.5L9 22l1.5-1.5L12 22l1.5-1.5L15 22l1.5-1.5L18 22l1.5-1.5L21 22V2l-1.5 1.5L18 2l-1.5 1.5L15 2l-1.5 1.5L12 2l-1.5 1.5L9 2 7.5 3.5 6 2 4.5 3.5 3 2v20z"),
        Map.entry("reports", "M5 9.2h3V19H5zM10.6 5h2.8v14h-2.8zm5.6 8H19v6h-2.8z"),
        Map.entry("logout", "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z"),
        Map.entry("lock", "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z"),
        Map.entry("person", "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"),
        Map.entry("search", "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"),
        Map.entry("plus", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"),
        Map.entry("delete", "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"),
        Map.entry("check", "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"),
        Map.entry("print", "M19 8H5c-1.66 0-3 1.34-3 3v6h4v4h12v-4h4v-6c0-1.66-1.34-3-3-3zm-3 11H8v-5h8v5zm3-7c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm-1-9H6v4h12V3z"),
        Map.entry("eye", "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z"),
        Map.entry("shield", "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z"),
        Map.entry("card", "M20 4H4c-1.11 0-1.99.89-1.99 2L2 18c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V6c0-1.11-.89-2-2-2zm0 14H4v-6h16v6zm0-10H4V6h16v2z"),
        Map.entry("clock", "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z"),
        Map.entry("heart", "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"),
        Map.entry("menu", "M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z"),
        Map.entry("staff", "M15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm-9-2V7H4v3H1v2h3v3h2v-3h3v-2H6zm9 4c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"),
        Map.entry("settings", "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z"),
        Map.entry("moon", "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9 9-4.03 9-9c0-.46-.04-.92-.1-1.36-.98 1.37-2.58 2.26-4.4 2.26-2.98 0-5.4-2.42-5.4-5.4 0-1.81.89-3.42 2.26-4.4-.44-.06-.9-.1-1.36-.1z"),
        Map.entry("sun", "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2c.55 0 1-.45 1-1s-.45-1-1-1H2c-.55 0-1 .45-1 1s.45 1 1 1zm18 0h2c.55 0 1-.45 1-1s-.45-1-1-1h-2c-.55 0-1 .45-1 1s.45 1 1 1zM11 2v2c0 .55.45 1 1 1s1-.45 1-1V2c0-.55-.45-1-1-1s-1 .45-1 1zm0 18v2c0 .55.45 1 1 1s1-.45 1-1v-2c0-.55-.45-1-1-1s-1 .45-1 1zM5.99 4.58c-.39-.39-1.03-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41L5.99 4.58zm12.37 12.37c-.39-.39-1.030-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0 .39-.39.39-1.03 0-1.41l-1.06-1.06zm1.06-10.96c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06zM7.05 18.36c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06z"),
        Map.entry("warning", "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z"),
        Map.entry("filter", "M10 18h4v-2h-4v2zM3 6v2h18V6H3zm3 7h12v-2H6v2z"),
        Map.entry("close", "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"),
        Map.entry("power", "M13 3h-2v10h2V3zm4.83 2.17l-1.42 1.42C17.99 7.86 19 9.81 19 12c0 3.87-3.13 7-7 7s-7-3.13-7-7c0-2.19 1.01-4.14 2.58-5.42L6.17 5.17C4.23 6.82 3 9.26 3 12c0 4.97 4.03 9 9 9s9-4.03 9-9c0-2.74-1.23-5.18-3.17-6.83z"));

    // An icon drawn as a CSS shape, so stylesheets can colour it (style class "icon")
    static Region icon(String name, double size) {
        Region r = new Region();
        r.setStyle("-fx-shape: \"" + ICONS.get(name) + "\";");
        r.setMinSize(size, size);
        r.setPrefSize(size, size);
        r.setMaxSize(size, size);
        r.getStyleClass().add("icon");
        return r;
    }

    // An icon in a soft teal circle
    static StackPane badge(String name, double size) {
        StackPane b = new StackPane(icon(name, size * 0.5));
        b.getStyleClass().add("badge");
        b.setMinSize(size, size);
        b.setMaxSize(size, size);
        return b;
    }

    static Button button(String text, String icon, String... styles) {
        Button b = new Button(text, icon == null ? null : icon(icon, 15));
        b.setGraphicTextGap(8);
        b.getStyleClass().addAll(styles);
        return b;
    }

    // A text field with an icon inside on the left
    static StackPane withIcon(TextField field, String icon) {
        Region i = icon(icon, 15);
        StackPane.setAlignment(i, Pos.CENTER_LEFT);
        StackPane.setMargin(i, new Insets(0, 0, 0, 12));
        i.setMouseTransparent(true);
        field.getStyleClass().add("with-icon");
        Motion.liveIcon(field, i);
        StackPane box = new StackPane(field, i);
        box.getStyleClass().add("icon-field");              // the icon turns teal while the field has the focus
        return box;
    }

    static TextField search(String prompt) {
        TextField t = new TextField();
        t.setPromptText(prompt);
        t.setPrefWidth(260);
        t.setMinWidth(150);
        return t;
    }

    // Round avatar with initials
    static StackPane avatar(String name, double size) {
        String[] parts = name.replace("Dr. ", "").trim().split("\\s+");
        String initials = (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
        Label l = label(initials, "avatar-text");
        l.setStyle("-fx-font-size: " + Math.round(size * 0.38) + "px;");
        StackPane a = new StackPane(l);
        a.getStyleClass().add("avatar");
        a.setMinSize(size, size);
        a.setMaxSize(size, size);
        return a;
    }

    // ---------- Layout ----------

    // White rounded panel
    static VBox card(Node... children) {
        VBox c = new VBox(12, children);
        c.getStyleClass().add("card");
        return c;
    }

    // Page title + subtitle on the left, actions on the right
    static HBox header(String title, String subtitle, Node... actions) {
        VBox text = new VBox(4, label(title, "page-title"), label(subtitle, "muted"));
        HBox h = new HBox(10, text, grow());
        h.getChildren().addAll(actions);
        for (Node a : actions) if (a instanceof Region r) r.setMinWidth(Region.USE_PREF_SIZE);   // buttons never squeeze
        text.setMinWidth(0);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("page-head");
        return h;
    }

    static Label label(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }

    // A small caption above an input
    static VBox field(String caption, Node input) {
        VBox v = new VBox(5, label(caption, "caption"), input);
        v.getStyleClass().add("field");                      // the caption turns teal while its input has the focus
        return v;
    }

    // Empty space that stretches
    static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    // ---------- Tables ----------

    static TableView<String[]> table() {
        TableView<String[]> t = new TableView<>();
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        loading(t);
        t.widthProperty().addListener((o, a, w) -> fit(t));
        return t;
    }

    // While rows are on their way the empty table shows skeleton rows...
    static void loading(TableView<String[]> t) {
        t.getItems().clear();
        t.setPlaceholder(Motion.tableBones(8));
    }

    // ...and once they have arrived, a friendly "nothing here" if there are none
    static void ready(TableView<String[]> t) {
        if (t.getPlaceholder() instanceof VBox v && v.getStyleClass().contains("skeleton-table")) {
            VBox empty = new VBox(8, badge("search", 44), label("Nothing to show yet", "muted"));
            empty.setAlignment(Pos.CENTER);
            t.setPlaceholder(empty);
            Motion.pop(empty);
        }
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

    // Sizes each column to its content. If everything fits, the columns share the spare space;
    // if not, the table scrolls sideways instead of squeezing the text.
    static void fit(TableView<String[]> t) {
        if (!t.getColumns().isEmpty()) ready(t);       // columns are only made once data has loaded
        double total = 0;
        for (int i = 0; i < t.getColumns().size(); i++) {
            TableColumn<String[], ?> c = t.getColumns().get(i);
            int chars = c.getText().length() + 2;
            int n = 0;
            for (String[] row : t.getItems()) {
                if (n++ > 300) break;
                if (i < row.length && row[i] != null) chars = Math.max(chars, row[i].length());
            }
            double w = Math.min(360, chars * 7.6 + 30);
            c.setPrefWidth(w);
            if (c.isVisible()) total += w;
        }
        // Switching the policy off and on again makes the table share the spare width out again
        // (needed when the same table gets new columns, e.g. another report)
        t.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        if (total + 24 <= t.getWidth()) t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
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

    // Currencies for Settings > Currency: code, symbol, name. Only the symbol changes; amounts are not converted.
    static final String[][] CURRENCIES = {
        {"USD", "$", "US dollar"}, {"NGN", "₦", "Nigerian naira"}, {"EUR", "€", "Euro"},
        {"GBP", "£", "British pound"}, {"INR", "₹", "Indian rupee"}, {"GHS", "GH₵", "Ghanaian cedi"},
        {"KES", "KSh ", "Kenyan shilling"}, {"ZAR", "R ", "South African rand"}};

    static String currency() { return prefs.get("currency", "USD"); }

    static String symbol() {
        for (String[] c : CURRENCIES) if (c[0].equals(currency())) return c[1];
        return "$";
    }

    static String money(BigDecimal v) {
        return symbol() + String.format("%,.2f", v == null ? BigDecimal.ZERO : v);
    }

    static String money(String v) {
        return money(v == null ? null : new BigDecimal(v));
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

    // Dialogs are separate windows, so give them the app's stylesheet and icon too
    static void style(Dialog<?> d) {
        if (Main.stage != null && Main.stage.getScene() != null)
            d.getDialogPane().getStylesheets().setAll(Main.stage.getScene().getStylesheets());
        d.getDialogPane().getStyleClass().add("app-dialog");
        theme(d.getDialogPane());
    }

    // ---------- Logo ----------

    // Placeholder logo until the real one is ready: a white medical cross on a teal rounded square
    static Image logo(int size) {
        return logo(size, Color.web(TEAL), Color.WHITE);
    }

    // On teal backgrounds (title bar, slideshow) the logo turns white with a teal cross
    static Image logo(int size, Color square, Color cross) {
        Canvas c = new Canvas(size, size);
        GraphicsContext g = c.getGraphicsContext2D();
        g.setFill(square);
        g.fillRoundRect(0, 0, size, size, size * 0.42, size * 0.42);
        g.setFill(cross);
        double thick = size * 0.2, len = size * 0.58;
        g.fillRect((size - thick) / 2, (size - len) / 2, thick, len);
        g.fillRect((size - len) / 2, (size - thick) / 2, len, thick);
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        return c.snapshot(p, null);
    }

    // The logo next to the app name
    static HBox brand(int size, String style) {
        Image mark = style.equals("bar-brand") ? logo(size, Color.WHITE, Color.web(TEAL)) : logo(size);
        HBox b = new HBox(10, new ImageView(mark), label("MediConnect", style));
        b.setAlignment(Pos.CENTER_LEFT);
        return b;
    }
}
