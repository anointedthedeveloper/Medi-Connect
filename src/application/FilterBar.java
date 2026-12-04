package application;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// A row of drop-downs above a table that narrows the rows, e.g. "Gender: Female" and "Age: 65 and over".
// It also takes the search box text, so search and filters work together.
public class FilterBar extends HBox {

    // One drop-down. options: what each choice keeps (by the value in that column).
    // With no options, the choices are the different values found in the column.
    record Filter(String label, String column, Map<String, Predicate<String>> options) { }

    static final String ALL = "All";

    FilteredList<String[]> rows;
    String[] columns = {};
    String query = "";
    Map<Filter, ComboBox<String>> boxes = new LinkedHashMap<>();
    Hyperlink reset = new Hyperlink("Clear filters");
    Runnable changed = () -> { };

    FilterBar(FilteredList<String[]> rows, Filter... filters) {
        super(14);
        this.rows = rows;
        getStyleClass().add("filter-bar");
        setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Filter", UI.icon("filter", 15));
        title.getStyleClass().add("filter-title");
        title.setGraphicTextGap(6);
        getChildren().add(title);
        for (Filter f : filters) {
            ComboBox<String> box = new ComboBox<>();
            box.getItems().add(ALL);
            if (f.options() != null) box.getItems().addAll(f.options().keySet());
            box.setValue(ALL);
            box.getStyleClass().add("filter-box");
            box.valueProperty().addListener((o, a, v) -> apply());
            boxes.put(f, box);
            HBox group = new HBox(6, UI.label(f.label(), "filter-label"), box);
            group.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(group);
        }
        reset.setOnAction(e -> boxes.values().forEach(b -> b.setValue(ALL)));
        reset.setVisible(false);
        getChildren().addAll(UI.grow(), reset);
    }

    void setQuery(String text) {
        query = text.trim().toLowerCase();
        apply();
    }

    // Call after the rows are loaded: remembers the column names and fills the "values found" drop-downs
    void setColumns(String[] names) {
        columns = names;
        for (var e : boxes.entrySet()) {
            if (e.getKey().options() != null) continue;
            int i = Arrays.asList(columns).indexOf(e.getKey().column());
            TreeSet<String> values = new TreeSet<>();
            for (String[] r : source()) if (i >= 0 && r[i] != null && !r[i].isBlank()) values.add(r[i]);
            ComboBox<String> box = e.getValue();
            String keep = box.getValue();
            List<String> items = new ArrayList<>(List.of(ALL));
            items.addAll(values);
            box.getItems().setAll(items);
            box.setValue(items.contains(keep) ? keep : ALL);
        }
        apply();
    }

    @SuppressWarnings("unchecked")
    ObservableList<String[]> source() {
        return (ObservableList<String[]>) rows.getSource();
    }

    void apply() {
        List<Predicate<String[]>> tests = new ArrayList<>();
        if (!query.isEmpty())
            tests.add(row -> Arrays.stream(row).anyMatch(v -> v != null && v.toLowerCase().contains(query)));
        boolean any = false;
        for (var e : boxes.entrySet()) {
            String choice = e.getValue().getValue();
            if (choice == null || choice.equals(ALL)) continue;
            any = true;
            Filter f = e.getKey();
            int i = Arrays.asList(columns).indexOf(f.column());
            Predicate<String> keep = f.options() == null ? choice::equals : f.options().get(choice);
            tests.add(row -> i >= 0 && row[i] != null && keep.test(row[i]));
        }
        reset.setVisible(any);
        rows.setPredicate(row -> tests.stream().allMatch(t -> t.test(row)));
        // An empty table says why: nothing found, or nothing there yet
        if (getParent() != null)
            for (var n : getParent().getChildrenUnmodifiable())
                if (n instanceof TableView<?> t && t.getPlaceholder() instanceof VBox v && v.getChildren().get(1) instanceof Label l)
                    l.setText(any || !query.isEmpty() ? "Nothing matches the search or filters" : "Nothing to show yet");
        changed.run();
    }

    // ----- Ready-made filters -----

    // The different values in a column, e.g. every specialization
    static Filter values(String label, String column) {
        return new Filter(label, column, null);
    }

    // Choices written out: name, test, name, test ...
    @SuppressWarnings("unchecked")
    static Filter of(String label, String column, Object... pairs) {
        Map<String, Predicate<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], (Predicate<String>) pairs[i + 1]);
        return new Filter(label, column, m);
    }

    // When something happened, by a date column (works with "2026-12-04" and "2026-12-04 10:30")
    static Filter dates(String label, String column) {
        LocalDate today = LocalDate.now();
        return of(label, column,
                "Today", (Predicate<String>) v -> date(v).equals(today),
                "Last 7 days", (Predicate<String>) v -> !date(v).isBefore(today.minusDays(6)),
                "Last 30 days", (Predicate<String>) v -> !date(v).isBefore(today.minusDays(29)),
                "This month", (Predicate<String>) v -> date(v).withDayOfMonth(1).equals(today.withDayOfMonth(1)),
                "This year", (Predicate<String>) v -> date(v).getYear() == today.getYear());
    }

    // A number column split into ranges, e.g. ages: "0-17", "18-64", "65-" (no end)
    static Filter ranges(String label, String column, String... ranges) {
        Object[] pairs = new Object[ranges.length * 2];
        for (int k = 0; k < ranges.length; k++) {
            String[] ends = ranges[k].split("-", -1);
            double lo = Double.parseDouble(ends[0]), hi = ends[1].isEmpty() ? Double.MAX_VALUE : Double.parseDouble(ends[1]);
            pairs[k * 2] = ends[1].isEmpty() ? ends[0] + " and over" : ends[0] + " to " + ends[1];
            pairs[k * 2 + 1] = (Predicate<String>) v -> { double n = number(v); return n >= lo && n <= hi; };
        }
        return of(label, column, pairs);
    }

    static LocalDate date(String v) {
        try { return LocalDate.parse(v.substring(0, 10)); }
        catch (RuntimeException e) { return LocalDate.MIN; }
    }

    static double number(String v) {
        try { return Double.parseDouble(v); }
        catch (RuntimeException e) { return Double.NaN; }
    }
}
