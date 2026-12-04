package application;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// The main menu: a black sidebar on the left, the chosen screen on the right.
public class Dashboard extends BorderPane {

    ToggleGroup menu = new ToggleGroup();

    Dashboard() {
        VBox side = new VBox(4, UI.label("MediConnect", "brand"), UI.label("Philadelphia Medical Center", "muted"));
        side.getStyleClass().add("sidebar");
        side.getChildren().add(spacer(18));

        for (String name : new String[]{"Home", "Doctors", "Patients", "Visits", "Billing", "Reports"}) {
            ToggleButton b = new ToggleButton(name);
            b.setToggleGroup(menu);
            b.getStyleClass().add("nav");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> open(name));   // open() also keeps this button highlighted
            side.getChildren().add(b);
        }

        Button password = sideButton("Change password"), logout = sideButton("Log out"), exit = sideButton("Exit");
        password.setOnAction(e -> changePassword());
        logout.setOnAction(e -> Main.show(new LoginView()));
        exit.setOnAction(e -> { if (UI.confirm("Exit MediConnect?")) Platform.exit(); });
        Label who = UI.label(Main.staffName + "  ·  " + Main.staffId, "muted");
        side.getChildren().addAll(UI.grow(), who, spacer(6), password, logout, exit);

        setLeft(side);
        open("Home");
    }

    void open(String name) {
        for (Toggle t : menu.getToggles()) if (((ToggleButton) t).getText().equals(name)) t.setSelected(true);
        setCenter(switch (name) {
            case "Doctors" -> new DoctorView();
            case "Patients" -> new PatientView();
            case "Visits" -> new VisitView();
            case "Billing" -> new BillingView();
            case "Reports" -> new ReportsView();
            default -> home();
        });
    }

    // Home: today's figures and the latest visits
    Node home() {
        HBox tiles = new HBox(12);
        TableView<String[]> recent = UI.table();
        try {
            tiles.getChildren().addAll(
                tile("Doctors", DB.value("SELECT COUNT(*) FROM Doctor")),
                tile("Patients", DB.value("SELECT COUNT(*) FROM Patient")),
                tile("Visits today", DB.value("SELECT COUNT(*) FROM PatientDetails WHERE VisitDate = CURDATE()")),
                tile("Collected this month", UI.money(DB.value(
                    "SELECT SUM(BillAmount) FROM Bill WHERE YEAR(BillDate) = YEAR(CURDATE()) AND MONTH(BillDate) = MONTH(CURDATE())"))),
                tile("Unpaid balance", UI.money(DB.value(
                    "SELECT (SELECT COALESCE(SUM(ConsFees + OtherExpenses), 0) FROM PatientDetails) - (SELECT COALESCE(SUM(BillAmount), 0) FROM Bill)"))));
            UI.show(recent, DB.query("SELECT v.VisitDate, p.Name AS Patient, d.Name AS Doctor, v.Ailment, v.CheckupVisitNumber AS Visit "
                    + "FROM PatientDetails v JOIN Patient p ON p.PatientID = v.PatientID JOIN Doctor d ON d.DoctorID = v.DoctorID "
                    + "ORDER BY v.VisitDate DESC, v.PatientDetailsID DESC LIMIT 10"));
        } catch (SQLException e) {
            tiles.getChildren().setAll(UI.label("Could not load figures: " + e.getMessage(), "bad"));
        }
        Label today = UI.label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")), "muted");
        VBox page = new VBox(18, new VBox(2, UI.label("Welcome, " + Main.staffName, "page-title"), today),
                tiles, UI.label("Latest visits", "title"), recent);
        VBox.setVgrow(recent, Priority.ALWAYS);
        page.setPadding(new Insets(22, 24, 24, 24));
        return page;
    }

    VBox tile(String caption, String value) {
        VBox t = new VBox(4, UI.label(caption, "muted"), UI.label(value, "tile-value"));
        t.getStyleClass().add("tile");
        t.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(t, Priority.ALWAYS);
        return t;
    }

    // Checks the current password, then saves the hash of the new one
    void changePassword() {
        PasswordField current = new PasswordField(), fresh = new PasswordField(), again = new PasswordField();
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Change password");
        d.initOwner(Main.stage);
        UI.style(d);
        d.getDialogPane().setContent(new VBox(10, UI.field("Current password", current),
                UI.field("New password (6+ characters, letters and numbers)", fresh), UI.field("Type the new password again", again)));
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, e -> {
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
        if (d.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) UI.info("Password changed.");
    }

    Button sideButton(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("nav");
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    Region spacer(double height) {
        Region r = new Region();
        r.setMinHeight(height);
        return r;
    }
}
