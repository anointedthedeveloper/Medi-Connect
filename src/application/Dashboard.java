package application;

import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// After login: a green sidebar menu on the left, the chosen page on the right.
public class Dashboard extends BorderPane {

    ToggleGroup menu = new ToggleGroup();
    String[][] pages = {{"Home", "home"}, {"Doctors", "doctor"}, {"Patients", "patients"},
                        {"Visits", "visits"}, {"Billing", "billing"}, {"Reports", "reports"}};

    Dashboard() {
        Main.setUser(Main.staffName, Main.staffId);

        VBox side = new VBox(4, UI.label("MENU", "side-caption"));
        side.getStyleClass().add("sidebar");
        for (String[] p : pages) {
            ToggleButton b = new ToggleButton(p[0], UI.icon(p[1], 18));
            b.setGraphicTextGap(12);
            b.setToggleGroup(menu);
            b.getStyleClass().add("nav");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> open(p[0]));   // open() also keeps this button highlighted
            side.getChildren().add(b);
        }

        Button password = sideButton("Change password", "lock"), logout = sideButton("Log out", "logout"), exit = sideButton("Exit", "power");
        password.setOnAction(e -> changePassword());
        logout.setOnAction(e -> Main.show(new LoginView()));
        exit.setOnAction(e -> { if (UI.confirm("Exit MediConnect?")) Platform.exit(); });
        side.getChildren().addAll(UI.grow(), UI.label("ACCOUNT", "side-caption"), password, logout, exit);

        // Responsive: a slimmer sidebar on narrow windows (the title bar's brand area follows it)
        widthProperty().addListener((o, a, w) -> {
            double rail = w.doubleValue() >= 1100 ? 240 : 200;
            side.setPrefWidth(rail);
            side.setMinWidth(rail);
            Main.setRail(rail);
        });

        setLeft(side);
        open("Home");
    }

    void open(String name) {
        for (Toggle t : menu.getToggles()) if (((ToggleButton) t).getText().equals(name)) t.setSelected(true);
        Main.setPage(name);
        Node page = switch (name) {
            case "Doctors" -> new DoctorView();
            case "Patients" -> new PatientView();
            case "Visits" -> new VisitView();
            case "Billing" -> new BillingView();
            case "Reports" -> new ReportsView();
            default -> home();
        };
        page.getStyleClass().add("page");
        setCenter(page);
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
            values[i] = UI.label("-", "stat-value");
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
        VBox bars = new VBox(14);
        VBox deptCard = UI.card(cardTitle("Busiest departments", "Visits in the last 30 days"), bars);
        deptCard.setPrefWidth(360);
        deptCard.setMinWidth(300);
        HBox lower = new HBox(16, visitsCard, deptCard);
        HBox.setHgrow(visitsCard, Priority.ALWAYS);
        VBox.setVgrow(lower, Priority.ALWAYS);

        VBox page = new VBox(20, head, tiles, lower);
        page.setPadding(new Insets(26, 28, 28, 28));
        page.getStyleClass().add("home");

        // Responsive: the two lower cards stack on narrow windows
        page.widthProperty().addListener((o, a, w) -> {
            boolean narrow = w.doubleValue() < 1050;
            for (Button b : new Button[]{newPatient, newVisit}) { b.setVisible(!narrow); b.setManaged(!narrow); }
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

        UI.async("Loading today's figures...", () -> {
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
            for (int i = 0; i < values.length; i++) values[i].setText(v.get(i));
            UI.show(recent, (DB.Result) res[1]);
            List<String[]> rows = ((DB.Result) res[2]).rows();
            double max = rows.isEmpty() ? 1 : Double.parseDouble(rows.get(0)[1]);
            for (String[] row : rows) {
                ProgressBar bar = new ProgressBar(Double.parseDouble(row[1]) / max);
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

    // Checks the current password, then saves the hash of the new one
    void changePassword() {
        PasswordField current = new PasswordField(), fresh = new PasswordField(), again = new PasswordField();
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Change password");
        d.initOwner(Main.stage);
        UI.style(d);
        VBox body = new VBox(12, cardTitle("Change your password", "Use 6 to 30 characters, with letters and numbers."),
                UI.field("Current password", current), UI.field("New password", fresh), UI.field("Type the new password again", again));
        body.setPrefWidth(360);
        d.getDialogPane().setContent(body);
        ButtonType save = new ButtonType("Change password", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, e -> {
            String problem = null;
            try {
                String pw = fresh.getText();
                if (DB.value("SELECT 1 FROM Staff WHERE StaffID = ? AND Password = ?", Main.staffId, DB.hash(Main.staffId, current.getText())) == null)
                    problem = "The current password is wrong.";
                else if (pw.length() < 6 || pw.length() > 30 || !pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*"))
                    problem = "The new password needs 6 to 30 characters, with at least one letter and one number.";
                else if (!pw.equals(again.getText()))
                    problem = "The two new passwords don't match.";
                else if (pw.equals(current.getText()))
                    problem = "The new password must be different from the current one.";
                else
                    DB.update("UPDATE Staff SET Password = ? WHERE StaffID = ?", DB.hash(Main.staffId, pw), Main.staffId);
            } catch (SQLException ex) {
                problem = "Could not change the password: " + ex.getMessage();
            }
            if (problem != null) {
                UI.error(problem);
                e.consume();                   // keep the dialog open
            }
        });
        if (d.showAndWait().orElse(ButtonType.CANCEL) == save) UI.info("Password changed.");
    }

    Button sideButton(String text, String icon) {
        Button b = new Button(text, UI.icon(icon, 18));
        b.setGraphicTextGap(12);
        b.getStyleClass().add("nav");
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }
}
