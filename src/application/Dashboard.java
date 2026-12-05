package application;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

// After login: the sidebar menu on the left (it folds to icons), the chosen page on the right.
// Each role only sees the pages it needs.
public class Dashboard extends BorderPane {

    ToggleGroup menu = new ToggleGroup();
    String[][] pages = {{"Home", "home"}, {"Doctors", "doctor"}, {"Patients", "patients"},
                        {"Visits", "visits"}, {"Billing", "billing"}, {"Reports", "reports"}, {"Staff", "staff"}};

    // Which pages each role can open (Home, Settings and Password are open to everyone)
    static final Map<String, List<String>> ACCESS = Map.of(
        "Administrator", List.of("Doctors", "Patients", "Visits", "Billing", "Reports", "Staff"),
        "Doctor",        List.of("Patients", "Visits", "Reports"),
        "Nurse",         List.of("Patients", "Visits"),
        "Receptionist",  List.of("Doctors", "Patients", "Visits", "Billing"),
        "Accountant",    List.of("Billing", "Reports"));
    static final List<String> ROLES = List.of("Administrator", "Doctor", "Nurse", "Receptionist", "Accountant");
    static boolean folded;                     // sidebar folded to icons (kept until the app closes)
    VBox side = new VBox(4);
    List<Labeled> items = new ArrayList<>();   // every sidebar button, to hide their text when folded
    List<Label> captions = new ArrayList<>();
    Timeline slide;

    Dashboard() {
        Main.setUser(Main.staffName, Main.staffId);

        side.getStyleClass().add("sidebar");
        side.getChildren().add(caption("MENU"));
        for (String[] p : pages) {
            if (!allowed(p[0])) continue;
            ToggleButton b = new ToggleButton(p[0], UI.icon(p[1], 18));
            b.setToggleGroup(menu);
            b.setOnAction(e -> open(p[0]));   // open() also keeps this button highlighted
            side.getChildren().add(item(b));
        }

        ToggleButton settings = item(new ToggleButton("Settings", UI.icon("settings", 18)));
        Button logout = item(new Button("Log out", UI.icon("logout", 18))),
               exit = item(new Button("Exit", UI.icon("power", 18)));
        settings.setToggleGroup(menu);
        settings.setOnAction(e -> open("Settings"));
        logout.setOnAction(e -> Main.show(new LoginView()));
        exit.setOnAction(e -> { if (UI.confirm("Exit MediConnect?")) Platform.exit(); });
        side.getChildren().addAll(UI.grow(), caption("ACCOUNT"), settings, logout, exit);

        // The menu button in the title bar folds the sidebar to icons and opens it again
        Main.onMenu = () -> { folded = !folded; fold(true); };
        widthProperty().addListener((o, a, w) -> fold(false));   // a slimmer sidebar on narrow windows

        setLeft(side);
        open("Home");
        Motion.stagger(side.getChildren(), 60, 35, -14, 0);    // the menu slides in, item by item
    }

    static boolean admin() {
        return "Administrator".equals(Main.staffRole);
    }

    static boolean allowed(String page) {
        return List.of("Home", "Settings", "Password").contains(page) || ACCESS.getOrDefault(Main.staffRole, List.of()).contains(page);
    }

    Label caption(String text) {
        Label l = UI.label(text, "side-caption");
        l.managedProperty().bind(l.visibleProperty());
        captions.add(l);
        return l;
    }

    <T extends ButtonBase> T item(T b) {
        b.setGraphicTextGap(12);
        b.getStyleClass().add("nav");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setTooltip(new Tooltip(b.getText()));
        items.add(b);
        return b;
    }

    // Folded: 68 px of icons. Open: 240 px (200 on narrow windows). animate: slide instead of jump.
    void fold(boolean animate) {
        double width = folded ? 68 : getWidth() >= 1100 ? 240 : 200;
        for (Labeled b : items) b.setContentDisplay(folded ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
        for (Label c : captions) c.setVisible(!folded);
        side.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("folded"), folded);
        Main.setRail(width);
        if (slide != null) slide.stop();
        if (!animate || UI.calm()) {
            side.setMinWidth(width);
            side.setPrefWidth(width);
            side.setMaxWidth(width);
            return;
        }
        slide = new Timeline(new KeyFrame(Duration.millis(180),
                new KeyValue(side.minWidthProperty(), width, Interpolator.EASE_BOTH),
                new KeyValue(side.prefWidthProperty(), width, Interpolator.EASE_BOTH),
                new KeyValue(side.maxWidthProperty(), width, Interpolator.EASE_BOTH)));
        slide.play();
    }

    void open(String name) {
        if (!allowed(name)) name = "Home";
        for (Toggle t : menu.getToggles()) ((ToggleButton) t).setSelected(false);
        String section = name.equals("Password") ? "Settings" : name;    // Password is a page inside Settings
        for (Toggle t : menu.getToggles()) if (((ToggleButton) t).getText().equals(section)) t.setSelected(true);
        Main.setPage(section);
        Node page = switch (name) {
            case "Doctors" -> new DoctorView();
            case "Patients" -> new PatientView();
            case "Visits" -> new VisitView();
            case "Billing" -> new BillingView();
            case "Reports" -> new ReportsView();
            case "Staff" -> new StaffView();
            case "Settings" -> new SettingsView();
            case "Password" -> new SettingsView("Password");
            default -> home();
        };
        page.getStyleClass().add("page");
        setCenter(page);
        if (!name.equals("Home")) Motion.enter(page);          // Home brings its cards in one by one instead
    }

    // ---------- Home ----------

    Node home() {
        int hour = LocalTime.now().getHour();
        String greeting = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
        Button newPatient = UI.button("New patient", "plus"), newVisit = UI.button("Record visit", "visits"),
               newBill = UI.button("Generate bill", "billing", "primary");
        newPatient.setOnAction(e -> open("Patients"));
        newVisit.setOnAction(e -> open("Visits"));
        newBill.setOnAction(e -> open("Billing"));
        newPatient.setVisible(allowed("Patients"));
        newVisit.setVisible(allowed("Visits"));
        newBill.setVisible(allowed("Billing"));
        for (Button b : new Button[]{newPatient, newVisit, newBill}) b.managedProperty().bind(b.visibleProperty());
        HBox head = UI.header(greeting + ", " + Main.staffName,
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")) + "  ·  Here is how the hospital is doing today.",
                newPatient, newVisit, newBill);

        // Five figure cards
        String[][] stats = {{"Doctors", "doctor", "on the medical team"}, {"Patients", "patients", "registered in total"},
                            {"Visits today", "visits", "patients seen today"}, {"Collected", "card", "this month"},
                            {"Unpaid", "billing", "still to collect"}};
        Label[] values = new Label[stats.length];
        FlowPane tiles = new FlowPane(16, 16);
        for (int i = 0; i < stats.length; i++) {
            values[i] = UI.label("", "stat-value");
            values[i].setGraphic(Motion.bone(i < 3 ? 56 : 110, 30));     // grey until the figure arrives
            Motion.pulse(values[i].getGraphic());
            HBox top = new HBox(UI.label(stats[i][0], "stat-caption"), UI.grow(), UI.badge(stats[i][1], 38));
            top.setAlignment(Pos.CENTER_LEFT);
            VBox t = new VBox(6, top, values[i], UI.label(stats[i][2], "muted"));
            t.getStyleClass().addAll("card", "stat");
            tiles.getChildren().add(t);
        }
        tiles.widthProperty().addListener((o, a, w) -> {
            int cols = w.doubleValue() >= 1100 ? 5 : w.doubleValue() >= 640 ? 3 : 2;
            double each = Math.floor((w.doubleValue() - 16 * (cols - 1)) / cols) - 1;
            for (Node t : tiles.getChildren()) ((Region) t).setPrefWidth(each);
        });

        // Latest visits + busiest departments
        TableView<String[]> recent = UI.table();
        VBox visitsCard = UI.card(cardTitle("Latest visits", "The ten most recent patient visits"), recent);
        VBox.setVgrow(recent, Priority.ALWAYS);
        VBox bars = new VBox(14), bones = new VBox(18);
        for (int i = 0; i < 5; i++) {                               // grey bars until the figures arrive
            Region track = Motion.bone(200, 8);
            track.setMaxWidth(Double.MAX_VALUE);
            bones.getChildren().add(new VBox(8, new HBox(Motion.bone(90 + i * 13 % 50, 12), UI.grow(), Motion.bone(46, 12)), track));
        }
        Motion.pulse(bones);
        bars.getChildren().add(bones);
        VBox deptCard = UI.card(cardTitle("Busiest departments", "Visits in the last 30 days"), bars);
        deptCard.setPrefWidth(360);
        deptCard.setMinWidth(300);
        HBox lower = new HBox(16, visitsCard, deptCard);
        HBox.setHgrow(visitsCard, Priority.ALWAYS);
        VBox.setVgrow(lower, Priority.ALWAYS);

        VBox page = new VBox(20, head, tiles, lower);
        page.setPadding(new Insets(26, 28, 28, 28));
        page.getStyleClass().add("home");
        Motion.enter(head);
        Motion.stagger(tiles.getChildren(), 60, 50, 0, 18);
        Motion.enter(lower, 320, 0, 18);

        // Responsive: the two lower cards stack on narrow windows
        page.widthProperty().addListener((o, a, w) -> {
            boolean narrow = w.doubleValue() < 1050;
            newPatient.setVisible(!narrow && allowed("Patients"));
            newVisit.setVisible(!narrow && allowed("Visits"));
            if (narrow && lower.getParent() == page) {
                page.getChildren().remove(lower);
                lower.getChildren().clear();
                page.getChildren().addAll(visitsCard, deptCard);
                deptCard.setPrefWidth(Region.USE_COMPUTED_SIZE);
                recent.setPrefHeight(300);
            } else if (!narrow && lower.getParent() != page) {
                page.getChildren().removeAll(visitsCard, deptCard);
                lower.getChildren().setAll(visitsCard, deptCard);
                deptCard.setPrefWidth(360);
                page.getChildren().add(lower);
            }
        });

        UI.load(() -> {
            List<String> v = List.of(
                DB.value("SELECT COUNT(*) FROM Doctor"),
                DB.value("SELECT COUNT(*) FROM Patient"),
                DB.value("SELECT COUNT(*) FROM PatientDetails WHERE VisitDate = CURDATE()"),
                UI.money(DB.value("SELECT SUM(BillAmount) FROM Bill WHERE YEAR(BillDate) = YEAR(CURDATE()) AND MONTH(BillDate) = MONTH(CURDATE())")),
                UI.money(DB.value("SELECT (SELECT COALESCE(SUM(ConsFees + OtherExpenses), 0) FROM PatientDetails) - (SELECT COALESCE(SUM(BillAmount), 0) FROM Bill)")));
            DB.Result r = DB.query("SELECT v.VisitDate, p.Name AS Patient, d.Name AS Doctor, v.Ailment, v.CheckupVisitNumber "
                    + "FROM PatientDetails v JOIN Patient p ON p.PatientID = v.PatientID JOIN Doctor d ON d.DoctorID = v.DoctorID "
                    + "ORDER BY v.VisitDate DESC, v.PatientDetailsID DESC LIMIT 10");
            DB.Result dept = DB.query("SELECT d.Specialization, COUNT(*) FROM PatientDetails v JOIN Doctor d ON d.DoctorID = v.DoctorID "
                    + "WHERE v.VisitDate >= CURDATE() - INTERVAL 30 DAY GROUP BY d.Specialization ORDER BY 2 DESC, 1 LIMIT 6");
            return new Object[]{v, r, dept};
        }, res -> {
            @SuppressWarnings("unchecked")
            List<String> v = (List<String>) res[0];
            for (int i = 0; i < values.length; i++) {
                values[i].setGraphic(null);
                Motion.countUp(values[i], v.get(i));
            }
            UI.show(recent, (DB.Result) res[1]);
            bars.getChildren().clear();
            List<String[]> rows = ((DB.Result) res[2]).rows();
            double max = rows.isEmpty() ? 1 : Double.parseDouble(rows.get(0)[1]);
            for (String[] row : rows) {
                ProgressBar bar = new ProgressBar();
                Motion.fill(bar, Double.parseDouble(row[1]) / max, bars.getChildren().size() * 70);
                bar.setMaxWidth(Double.MAX_VALUE);
                bar.getStyleClass().add("meter");
                HBox line = new HBox(UI.label(row[0], "mock-strong"), UI.grow(), UI.label(row[1] + (row[1].equals("1") ? " visit" : " visits"), "muted"));
                bars.getChildren().add(new VBox(6, line, bar));
            }
            if (rows.isEmpty()) bars.getChildren().add(UI.label("No visits in the last 30 days.", "muted"));
        }, e -> tiles.getChildren().setAll(UI.label("Could not load figures: " + e.getMessage(), "alert-bad")));

        // Scrolls when the window is short; otherwise the page fills the height
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("form-scroll");
        scroll.viewportBoundsProperty().addListener((o, a, b) -> page.setMinHeight(Math.max(640, b.getHeight())));
        return scroll;
    }

    static VBox cardTitle(String title, String subtitle) {
        return new VBox(2, UI.label(title, "card-title"), UI.label(subtitle, "muted"));
    }

    // ---------- Account ----------

    // The password rule for every account. Returns the problem, or null if the password is fine.
    static String weak(String pw) {
        if (pw.length() < 6 || pw.length() > 30 || !pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*"))
            return "The password needs 6 to 30 characters, with at least one letter and one number.";
        return null;
    }
}
