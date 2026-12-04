package application;

import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings: your profile, change password, light / dark theme, motion, and sign-in options.
// Theme and sign-in choices are kept on this computer (UI.prefs).
public class SettingsView extends ScrollPane {

    PasswordField current = new PasswordField(), fresh = new PasswordField(), again = new PasswordField();
    Button change = UI.button("Change password", "lock", "primary");
    Label message = new Label(" ");

    SettingsView() {
        // Profile
        HBox who = new HBox(14, UI.avatar(Main.staffName, 52),
                new VBox(3, UI.label(Main.staffName, "card-title"), UI.label(Main.staffRole + "  ·  Staff ID " + Main.staffId, "muted")));
        who.setAlignment(Pos.CENTER_LEFT);

        // Change password
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);
        change.setOnAction(e -> changePassword());
        GridPane grid = new GridPane(14, 12);
        grid.addRow(0, UI.field("Current password", current));
        grid.addRow(1, UI.field("New password", fresh), UI.field("Type the new password again", again));
        for (int i = 0; i < 2; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(50);
            grid.getColumnConstraints().add(c);
        }
        HBox changeRow = new HBox(change);
        VBox password = section("Password", "Use 6 to 30 characters, with at least one letter and one number.",
                grid, message, changeRow);

        // Appearance
        ToggleGroup theme = new ToggleGroup();
        HBox themes = new HBox();
        themes.getStyleClass().add("segmented");
        for (String[] t : new String[][]{{"Light", "sun"}, {"Dark", "moon"}}) {
            ToggleButton b = new ToggleButton(t[0], UI.icon(t[1], 15));
            b.setGraphicTextGap(8);
            b.setToggleGroup(theme);
            b.setPrefWidth(120);
            b.setSelected(t[0].equals("Dark") == UI.dark());
            b.setOnAction(e -> { b.setSelected(true); UI.setDark(t[0].equals("Dark")); });
            themes.getChildren().add(b);
        }
        themes.setMaxWidth(Region.USE_PREF_SIZE);
        CheckBox calm = new CheckBox("Reduce motion");
        calm.setSelected(UI.calm());
        calm.selectedProperty().addListener((o, a, on) -> UI.prefs.putBoolean("reduceMotion", on));
        VBox appearance = section("Appearance", "Dark mode is easier on the eyes at night. It applies to every screen at once.",
                UI.field("Theme", themes), option(calm, "Turns off the sliding sidebar and stops the login slideshow from changing by itself."));

        // Sign-in
        CheckBox remember = new CheckBox("Remember my staff ID on this computer");
        remember.setSelected(UI.prefs.getBoolean("rememberId", false));
        remember.selectedProperty().addListener((o, a, on) -> {
            UI.prefs.putBoolean("rememberId", on);
            if (on) UI.prefs.put("staffId", Main.staffId);
            else UI.prefs.remove("staffId");
        });
        VBox signIn = section("Sign-in", "Your password is never saved on this computer, only your staff ID.",
                option(remember, "The login screen fills in your staff ID, so you only type your password."));

        // About
        VBox about = section("About", "MediConnect 1.0 for Philadelphia Medical Center.",
                UI.label("Database: " + DB.url + DB.NAME, "muted"));

        // Two columns on wide windows (account | this computer), one column on narrow ones
        VBox left = new VBox(16, UI.card(who), password), right = new VBox(16, appearance, signIn, about);
        GridPane columns = new GridPane(16, 16);
        HBox.setHgrow(columns, Priority.ALWAYS);
        VBox page = new VBox(UI.header("Settings", "Your account and how MediConnect looks on this computer."), columns);
        columns.setPadding(new Insets(0, 28, 28, 28));

        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 1000;
            columns.getChildren().clear();
            columns.getColumnConstraints().clear();
            if (wide) {
                columns.add(left, 0, 0);
                columns.add(right, 1, 0);
                for (int i = 0; i < 2; i++) {
                    ColumnConstraints c = new ColumnConstraints();
                    c.setPercentWidth(50);
                    c.setFillWidth(true);
                    columns.getColumnConstraints().add(c);
                }
            } else {
                columns.add(left, 0, 0);
                columns.add(right, 0, 1);
                ColumnConstraints c = new ColumnConstraints();
                c.setPercentWidth(100);
                columns.getColumnConstraints().add(c);
            }
        });
        GridPane.setValignment(left, javafx.geometry.VPos.TOP);
        GridPane.setValignment(right, javafx.geometry.VPos.TOP);
        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("form-scroll");
    }

    VBox section(String title, String hint, Node... body) {
        VBox card = UI.card(Dashboard.cardTitle(title, hint));
        card.getChildren().addAll(body);
        card.setSpacing(14);
        return card;
    }

    VBox option(CheckBox box, String hint) {
        Label h = UI.label(hint, "muted");
        h.setWrapText(true);
        h.setPadding(new Insets(0, 0, 0, 26));
        return new VBox(3, box, h);
    }

    // Checks the current password, then saves the hash of the new one
    void changePassword() {
        String old = current.getText(), pw = fresh.getText();
        if (old.isEmpty()) { fail("Type your current password."); return; }
        String problem = Dashboard.weak(pw);
        if (problem == null && !pw.equals(again.getText())) problem = "The two new passwords don't match.";
        if (problem == null && pw.equals(old)) problem = "The new password must be different from the current one.";
        if (problem != null) { fail(problem); return; }
        UI.async("Changing your password...", () -> {
            if (DB.value("SELECT 1 FROM Staff WHERE StaffID = ? AND Password = ?", Main.staffId, DB.hash(Main.staffId, old)) == null) return false;
            DB.update("UPDATE Staff SET Password = ? WHERE StaffID = ?", DB.hash(Main.staffId, pw), Main.staffId);
            return true;
        }, ok -> {
            current.clear();
            if (!ok) { fail("The current password is wrong."); return; }
            fresh.clear();
            again.clear();
            message.setText("Password changed. Use the new one next time you sign in.");
            message.getStyleClass().setAll("label", "alert-good");
            message.setVisible(true);
        }, e -> fail("Could not change the password: " + e.getMessage()));
    }

    void fail(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-bad");
        message.setVisible(true);
    }
}
