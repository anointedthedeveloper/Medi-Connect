package application;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Callable;
import javafx.collections.*;
import javafx.collections.transformation.*;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// One reusable screen for a table: the records on the left, a form on the right,
// with Add, Update, Delete, Clear and a search box. DoctorView, PatientView and VisitView extend it.
// All database work runs in the background (UI.async) with the loading spinner showing.
public class RecordView extends BorderPane {

    // One input on the form.
    //   type:    id, auto, text, name, area, email, phone, int, decimal, choice, suggest, lookup, date
    //            add "?" for an optional field, e.g. "email?"
    //   max:     longest text allowed, or the biggest number for int / decimal
    //   options: items for choice / suggest, or for lookup the SQL that lists (id, name)
    record Field(String column, String label, String type, int max, String... options) {
        String kind() { return type.replace("?", ""); }
        boolean optional() { return type.endsWith("?") || kind().equals("id") || kind().equals("auto"); }
    }

    // What one load from the database brings back: the lookup lists and the records
    record Loaded(Map<String, List<String>> lookups, DB.Result records) { }

    String title, singular, tableName, prefix, select, key;
    Field[] fields;
    Map<String, Control> inputs = new LinkedHashMap<>();
    ObservableList<String[]> data = FXCollections.observableArrayList();
    FilteredList<String[]> filtered = new FilteredList<>(data);
    TableView<String[]> list = UI.table();
    FilterBar filters = new FilterBar(filtered);     // a screen adds its drop-downs with addFilters
    String[] columns = {};
    VBox side;
    VBox listCard;
    Label formTitle = UI.label("", "card-title"), formHint = UI.label("", "muted"), count = UI.label("", "count"), message = new Label(" ");
    Button add = UI.button("Add", "plus", "primary"), update = UI.button("Save changes", "check", "primary"),
           delete = UI.button("Delete", "delete", "danger"), clear = UI.button("Clear", null);

    RecordView(String title, String singular, String table, String prefix, String select, Field... fields) {
        this.title = title;
        this.singular = singular;
        this.tableName = table;
        this.prefix = prefix;
        this.select = select;
        this.fields = fields;
        key = fields[0].column();

        // Top: title, search and a New button
        TextField search = UI.search("Search " + title.toLowerCase());
        search.textProperty().addListener((o, a, text) -> filters.setQuery(text));
        filters.changed = this::showCount;
        Button fresh = UI.button("New " + singular, "plus", "primary");
        fresh.setOnAction(e -> { clearForm(); hideMessage(); inputs.values().stream().filter(c -> !(c instanceof TextField t && !t.isEditable())).findFirst().ifPresent(Control::requestFocus); });
        HBox top = UI.header(title, "Add, find and update " + title.toLowerCase() + ". Click a row to edit it.", UI.withIcon(search, "search"), fresh);

        // Left: the records in a card. Click one to edit it.
        SortedList<String[]> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(list.comparatorProperty());
        list.setItems(sorted);
        list.setTableMenuButtonVisible(true);     // the + in the header shows or hides columns
        list.getSelectionModel().selectedItemProperty().addListener((o, a, row) -> { if (row != null) edit(row); });
        HBox listHead = new HBox(10, UI.label("All " + title.toLowerCase(), "card-title"), count);
        listHead.setAlignment(Pos.CENTER_LEFT);
        listCard = UI.card(listHead, list);
        VBox.setVgrow(list, Priority.ALWAYS);

        // Right: the form in a card. The fields scroll; the message and buttons always stay in view.
        VBox form = new VBox(14);
        for (Field f : fields) {
            Control c = input(f);
            c.setMaxWidth(Double.MAX_VALUE);
            inputs.put(f.column(), c);
            form.getChildren().add(UI.field(f.label() + (f.type().endsWith("?") ? " (optional)" : ""), c));
        }
        add.setText("Add " + singular);
        add.setOnAction(e -> save(true));
        update.setOnAction(e -> save(false));
        delete.setOnAction(e -> delete());
        clear.setOnAction(e -> { clearForm(); hideMessage(); });
        HBox buttons = new HBox(8, add, update, delete, clear);
        for (Button b : new Button[]{add, update, delete, clear}) {
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.managedProperty().bind(b.visibleProperty());
        }
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        hideMessage();
        form.setPadding(new Insets(0, 12, 4, 0));
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("form-scroll");
        // The card is only as tall as its fields; the fields scroll only when the window is too short
        scroll.prefViewportHeightProperty().bind(form.heightProperty());
        VBox actions = new VBox(14, message, buttons);
        actions.setPadding(new Insets(0, 12, 0, 0));      // line up with the fields (room for the scroll bar)
        VBox card = UI.card(new VBox(2, formTitle, formHint), scroll, actions);
        card.getStyleClass().add("form");
        side = new VBox(card);

        setTop(top);
        setCenter(listCard);
        setRight(side);

        // Responsive: the form sits on the right on wide windows and moves under the list on narrow ones
        widthProperty().addListener((o, a, w) -> arrange(w.doubleValue()));

        clearForm();
        refresh(null);
    }

    void arrange(double width) {
        boolean narrow = width < 900;
        if (narrow && getRight() == side) {
            setRight(null);
            setBottom(side);
        } else if (!narrow && getBottom() == side) {
            setBottom(null);
            setRight(side);
        }
        BorderPane.setMargin(listCard, narrow ? new Insets(0, 20, 12, 20) : new Insets(0, 16, 24, 28));
        side.setPadding(narrow ? new Insets(0, 20, 20, 20) : new Insets(0, 28, 24, 0));
        side.setPrefWidth(narrow ? width : Math.max(340, Math.min(440, width * 0.32)));
        side.setPrefHeight(narrow ? Math.max(280, getHeight() * 0.45) : Region.USE_COMPUTED_SIZE);
    }

    // ---------- Inputs ----------

    Control input(Field f) {
        switch (f.kind()) {
            case "choice", "suggest", "lookup" -> {
                ComboBox<String> box = new ComboBox<>();
                if (!f.kind().equals("lookup")) box.getItems().addAll(f.options());
                box.setEditable(f.kind().equals("suggest"));   // suggest: pick from the list or type your own
                box.setVisibleRowCount(10);
                return box;
            }
            case "date" -> {
                DatePicker d = new DatePicker();
                d.setEditable(false);
                return d;
            }
            case "area" -> {
                TextArea a = new TextArea();
                a.setPrefRowCount(3);
                a.setWrapText(true);
                return a;
            }
            default -> {
                TextField t = new TextField();
                if (f.kind().equals("id") || f.kind().equals("auto")) {   // filled in by the app
                    t.setEditable(false);
                    t.setFocusTraversable(false);
                    t.setPromptText("Set automatically");
                    t.getStyleClass().add("locked");
                }
                return t;
            }
        }
    }

    static String read(Control c) {
        if (c instanceof TextInputControl t) return t.getText().trim();
        if (c instanceof DatePicker d) return d.getValue() == null ? "" : d.getValue().toString();
        if (c instanceof ComboBox<?> b) {
            Object v = b.isEditable() ? b.getEditor().getText() : b.getValue();
            return v == null ? "" : v.toString().trim();
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    static void write(Control c, String value) {
        String v = value == null ? "" : value;
        if (c instanceof TextInputControl t) t.setText(v);
        else if (c instanceof DatePicker d) d.setValue(v.isEmpty() ? null : LocalDate.parse(v.substring(0, 10)));
        else if (c instanceof ComboBox<?> box) {
            ComboBox<String> b = (ComboBox<String>) box;
            // A lookup item looks like "D001 - Dr. Ada Okafor", so match on the ID too
            String match = b.getItems().stream().filter(i -> i.equals(v) || i.startsWith(v + " - ")).findFirst()
                    .orElse(v.isEmpty() ? null : v);
            b.setValue(match);
            if (b.isEditable()) b.getEditor().setText(match == null ? "" : match);
        }
    }

    // Checks one input and turns it into the value to store. Throws with a readable message when it's wrong.
    Object value(Field f) {
        String s = read(inputs.get(f.column())), name = f.label();
        if (s.isEmpty()) {
            if (f.optional()) return null;
            throw new IllegalArgumentException(name + " is required.");
        }
        switch (f.kind()) {
            case "int", "auto" -> {
                int n;
                try { n = Integer.parseInt(s); }
                catch (NumberFormatException e) { throw new IllegalArgumentException(name + " must be a whole number."); }
                if (n < 0 || (f.max() > 0 && n > f.max())) throw new IllegalArgumentException(name + " must be from 0 to " + f.max() + ".");
                return n;
            }
            case "decimal" -> {
                BigDecimal n;
                try { n = new BigDecimal(s); }
                catch (NumberFormatException e) { throw new IllegalArgumentException(name + " must be a number."); }
                if (n.signum() <= 0 || n.compareTo(BigDecimal.valueOf(f.max())) > 0)
                    throw new IllegalArgumentException(name + " must be more than 0 and at most " + f.max() + ".");
                if (n.scale() > 2) throw new IllegalArgumentException(name + " can have at most 2 decimal places.");
                return n;
            }
            case "date" -> {
                LocalDate d = LocalDate.parse(s);
                if (d.isAfter(LocalDate.now())) throw new IllegalArgumentException(name + " can't be in the future.");
                return d;
            }
            case "lookup" -> { return s.split(" - ")[0]; }
            case "name" -> {
                if (!s.matches("[\\p{L} .'-]+")) throw new IllegalArgumentException(name + " can only have letters, spaces, dots, hyphens and apostrophes.");
            }
            case "email" -> {
                if (!s.matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) throw new IllegalArgumentException(name + " is not a valid e-mail address.");
            }
            case "phone" -> {
                s = s.replaceAll("[\\s-]", "");
                if (!s.matches("\\+?\\d{7,14}")) throw new IllegalArgumentException(name + " must be 7 to 14 digits (a + in front is allowed).");
            }
            case "choice" -> {
                if (!List.of(f.options()).contains(s)) throw new IllegalArgumentException("Pick a " + name.toLowerCase() + " from the list.");
            }
            default -> { }
        }
        if (s.length() > f.max()) throw new IllegalArgumentException(name + " can be at most " + f.max() + " characters.");
        return s;
    }

    // ---------- Actions ----------

    void save(boolean isNew) {
        String current = read(inputs.get(key));
        if (!isNew && current.isEmpty()) {
            fail("Pick a " + singular + " from the list first.");
            return;
        }
        Map<String, Object> values = new LinkedHashMap<>();
        try {
            for (Field f : fields) if (!f.column().equals(key)) values.put(f.column(), value(f));
        } catch (IllegalArgumentException e) {
            fail(e.getMessage());               // wrong input: nothing is sent to the database
            return;
        }
        UI.async("Saving " + singular + "...", () -> {
            beforeSave(values, isNew);
            List<Object> args = new ArrayList<>(values.values());
            String id = isNew ? DB.nextId(tableName, key, prefix) : current;
            if (isNew) {
                args.add(0, id);
                DB.update("INSERT INTO " + tableName + " (" + key + ", " + String.join(", ", values.keySet()) + ") VALUES ("
                        + "?, ".repeat(values.size()) + "?)", args.toArray());
            } else {
                args.add(id);
                DB.update("UPDATE " + tableName + " SET " + String.join(" = ?, ", values.keySet()) + " = ? WHERE " + key + " = ?", args.toArray());
            }
            return id;
        }, id -> refresh(() -> {
            select(id);
            ok((isNew ? "Added " : "Updated ") + singular + " " + id + ".");
        }), e -> fail("Could not save: " + e.getMessage()));
    }

    void delete() {
        String id = read(inputs.get(key));
        if (id.isEmpty()) return;
        if (!UI.confirm("Delete " + singular + " " + id + "? This can't be undone.")) return;
        UI.async("Deleting " + singular + "...", () -> DB.update("DELETE FROM " + tableName + " WHERE " + key + " = ?", id),
            n -> refresh(() -> {
                clearForm();
                ok("Deleted " + singular + " " + id + ".");
            }),
            e -> fail(e instanceof SQLIntegrityConstraintViolationException
                    ? "Can't delete " + singular + " " + id + ": visits or bills still use it."
                    : "Could not delete: " + e.getMessage()));
    }

    // A screen can override this to add or change values just before they are saved (runs in the background)
    void beforeSave(Map<String, Object> values, boolean isNew) throws SQLException { }

    // Reloads the records (and the lists of any lookup fields), then runs after (if given)
    void refresh(Runnable after) {
        // The first load shows skeleton rows; reloads after a save show the spinner
        Callable<Loaded> work = () -> {
            Map<String, List<String>> lookups = new HashMap<>();
            for (Field f : fields) {
                if (!f.kind().equals("lookup")) continue;
                List<String> items = new ArrayList<>();
                for (String[] r : DB.query(f.options()[0]).rows()) items.add(r[0] + " - " + r[1]);
                lookups.put(f.column(), items);
            }
            return new Loaded(lookups, DB.query(select));
        };
        java.util.function.Consumer<Loaded> done = loaded -> {
            loaded.lookups().forEach((column, items) -> {
                @SuppressWarnings("unchecked")
                ComboBox<String> box = (ComboBox<String>) inputs.get(column);
                String keep = box.getValue();
                box.getItems().setAll(items);
                box.setValue(keep);
            });
            DB.Result r = loaded.records();
            if (!Arrays.equals(columns, r.columns())) {
                columns = r.columns();
                UI.columns(list, columns);
                // Hide raw IDs of lookups (their names are shown) and long text. The + in the header shows them again.
                for (Field f : fields) {
                    int i = Arrays.asList(columns).indexOf(f.column());
                    if (i >= 0 && (f.kind().equals("lookup") || f.kind().equals("area"))) list.getColumns().get(i).setVisible(false);
                }
            }
            data.setAll(r.rows());
            filters.setColumns(columns);
            UI.fit(list);
            showCount();
            if (after != null) after.run();
        };
        java.util.function.Consumer<Throwable> failed = e -> fail("Could not load records: " + e.getMessage());
        if (columns.length == 0) UI.load(work, done, failed);
        else UI.async("Loading " + title.toLowerCase() + "...", work, done, failed);
    }

    // Adds a row of filter drop-downs between the list's title and the table
    void addFilters(FilterBar.Filter... chosen) {
        FilterBar bar = new FilterBar(filtered, chosen);
        bar.query = filters.query;
        bar.changed = this::showCount;
        listCard.getChildren().remove(filters);
        filters = bar;
        listCard.getChildren().add(1, bar);
        bar.setColumns(columns);
    }

    // Fills the form from a row of the list
    void edit(String[] row) {
        for (Field f : fields) {
            int i = Arrays.asList(columns).indexOf(f.column());
            if (i >= 0) write(inputs.get(f.column()), row[i]);
        }
        formTitle.setText("Edit " + singular + " " + read(inputs.get(key)));
        formHint.setText("Change the details, then save. Clear starts a new one.");
        editing(true);
        hideMessage();
    }

    void clearForm() {
        list.getSelectionModel().clearSelection();
        for (Field f : fields) write(inputs.get(f.column()), f.kind().equals("date") ? LocalDate.now().toString() : "");
        formTitle.setText("New " + singular);
        formHint.setText("Fill in the details, then click Add " + singular + ".");
        editing(false);
    }

    // New record: only Add and Clear. Editing: Save changes, Delete and Clear.
    void editing(boolean on) {
        add.setDisable(on);
        update.setDisable(!on);
        delete.setDisable(!on);
        add.setVisible(!on);
        update.setVisible(on);
        delete.setVisible(on);
    }

    void select(String id) {
        int k = Arrays.asList(columns).indexOf(key);
        for (String[] row : list.getItems()) {
            if (id.equals(row[k])) {
                list.getSelectionModel().select(row);
                list.scrollTo(row);
                return;
            }
        }
    }

    void showCount() {
        count.setText(filtered.size() == data.size() ? String.valueOf(data.size()) : filtered.size() + " of " + data.size());
    }

    void ok(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-good");
        message.setVisible(true);
        Motion.pop(message);
    }

    void fail(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-bad");
        message.setVisible(true);
        Motion.pop(message);
        Motion.shake(message);
    }

    void hideMessage() {
        message.setText(" ");
        message.setVisible(false);
    }
}
