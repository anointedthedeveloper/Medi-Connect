package application;

import java.util.List;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings: your profile, change password, light / dark theme, motion, and sign-in options.
// Theme and sign-in choices are kept on this computer (UI.prefs).
public class SettingsView extends ScrollPane {

    PasswordField current = new PasswordField(), fresh = new PasswordField(), again = new PasswordField();
    Button change = UI.button("Change password", "lock", "primary"), clear = UI.button("Clear", null);
    Label message = new Label(" "), strengthText = UI.label("", "strength-text");
    HBox strength = new HBox(6);
    VBox rules = new VBox(10);

    SettingsView() {
        // ----- Profile banner -----
        StackPane avatar = UI.avatar(Main.staffName, 68);
        Label name = UI.label(Main.staffName, "profile-name");
        HBox tags = new HBox(8, UI.label(Main.staffRole, "profile-chip"), UI.label("Staff ID " + Main.staffId, "profile-chip"));
        HBox who = new HBox(18, avatar, new VBox(8, name, tags));
        who.setAlignment(Pos.CENTER_LEFT);
        FlowPane pages = new FlowPane(6, 6);
        for (String p : pagesFor(Main.staffRole)) pages.getChildren().add(UI.label(p, "profile-page"));
        pages.setPrefWrapLength(420);
        pages.setAlignment(Pos.CENTER_RIGHT);
        VBox access = new VBox(8, UI.label("PAGES YOU CAN OPEN", "profile-caption"), pages);
        access.setAlignment(Pos.CENTER_RIGHT);
        HBox banner = new HBox(24, who, UI.grow(), access);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.getStyleClass().add("profile-banner");

        // ----- Password -----
        for (int i = 0; i < 4; i++) {
            Region seg = new Region();
            seg.getStyleClass().add("strength-seg");
            HBox.setHgrow(seg, Priority.ALWAYS);
            seg.setMaxWidth(Double.MAX_VALUE);
            strength.getChildren().add(seg);
        }
        strength.setAlignment(Pos.CENTER_LEFT);
        HBox strengthRow = new HBox(12, strength, strengthText);
        strengthRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(strength, Priority.ALWAYS);
        strengthText.setMinWidth(70);

        current.setPromptText("Your current password");
        fresh.setPromptText("At least 6 characters");
        again.setPromptText("The same new password");
        VBox inputs = new VBox(16,
                UI.field("Current password", UI.withIcon(current, "lock")),
                new VBox(6, UI.label("New password", "caption"), UI.withIcon(fresh, "lock"), strengthRow),
                UI.field("Type the new password again", UI.withIcon(again, "lock")));

        Label rulesTitle = UI.label("Your new password needs", "caption");
        VBox rulesBox = new VBox(12, rulesTitle, rules);
        rulesBox.getStyleClass().add("rules-box");
        for (javafx.beans.value.ObservableValue<String> v : List.of(current.textProperty(), fresh.textProperty(), again.textProperty()))
            v.addListener((o, a, b) -> refresh());

        GridPane body = new GridPane(24, 0);
        body.add(inputs, 0, 0);
        body.add(rulesBox, 1, 0);
        ColumnConstraints c1 = new ColumnConstraints(), c2 = new ColumnConstraints();
        c1.setPercentWidth(58);
        c2.setPercentWidth(42);
        body.getColumnConstraints().addAll(c1, c2);
        GridPane.setValignment(rulesBox, VPos.TOP);

        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);
        change.setOnAction(e -> changePassword());
        clear.setOnAction(e -> { current.clear(); fresh.clear(); again.clear(); message.setVisible(false); });
        HBox buttons = new HBox(10, change, clear);
        VBox password = section("lock", "Password", "Change the password you sign in with.", body, message, buttons);
        refresh();

        // ----- Appearance -----
        ToggleGroup theme = new ToggleGroup();
        HBox themes = new HBox(14, themeTile("Light", false, theme), themeTile("Dark", true, theme));
        CheckBox calm = new CheckBox("Reduce motion");
        calm.setSelected(UI.calm());
        calm.selectedProperty().addListener((o, a, on) -> UI.prefs.putBoolean("reduceMotion", on));
        VBox appearance = section("sun", "Appearance", "Dark mode is easier on the eyes at night. It changes every screen at once.",
                themes, new Separator(), option(calm, "Turns off the sliding sidebar and stops the login slideshow from changing by itself."));

        // ----- Sign-in -----
        CheckBox remember = new CheckBox("Remember my staff ID on this computer");
        remember.setSelected(UI.prefs.getBoolean("rememberId", false));
        remember.selectedProperty().addListener((o, a, on) -> {
            UI.prefs.putBoolean("rememberId", on);
            if (on) UI.prefs.put("staffId", Main.staffId);
            else UI.prefs.remove("staffId");
        });
        VBox signIn = section("shield", "Sign-in", "Your password is never saved on this computer, only your staff ID.",
                option(remember, "The login screen fills in your staff ID, so you only type your password."));

        // ----- About -----
        GridPane facts = new GridPane(24, 10);
        String[][] rows = {{"Version", "MediConnect 1.0"}, {"Hospital", "Philadelphia Medical Center"},
                {"Database", DB.url + DB.NAME}, {"Java", System.getProperty("java.version")},
                {"JavaFX", String.valueOf(System.getProperty("javafx.runtime.version"))}};
        for (int i = 0; i < rows.length; i++) facts.addRow(i, UI.label(rows[i][0], "muted"), UI.label(rows[i][1], "fact"));
        VBox about = section("settings", "About", "The version and where the data is kept.", facts);

        // ----- Layout: banner on top, then two columns (one column on narrow windows) -----
        VBox left = new VBox(16, password), right = new VBox(16, appearance, signIn, about);
        GridPane columns = new GridPane(16, 16);
        VBox page = new VBox(16, UI.header("Settings", "Your account and how MediConnect looks on this computer."), banner, columns);
        page.setPadding(new Insets(0, 28, 28, 28));
        page.getStyleClass().add("settings");

        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 1100;
            columns.getChildren().clear();
            columns.getColumnConstraints().clear();
            columns.add(left, 0, 0);
            columns.add(right, wide ? 1 : 0, wide ? 0 : 1);
            for (int i = 0; i < (wide ? 2 : 1); i++) {
                ColumnConstraints c = new ColumnConstraints();
                c.setPercentWidth(wide ? (i == 0 ? 56 : 44) : 100);
                columns.getColumnConstraints().add(c);
            }
            body.getChildren().remove(rulesBox);
            body.getColumnConstraints().clear();
            if (w.doubleValue() >= 1400 || !wide) {          // room for the checklist beside the boxes
                body.add(rulesBox, 1, 0);
                body.getColumnConstraints().addAll(c1, c2);
            } else body.add(rulesBox, 0, 1);
            body.setVgap(16);
            access.setVisible(w.doubleValue() >= 900);
            access.setManaged(w.doubleValue() >= 900);
        });
        GridPane.setValignment(left, VPos.TOP);
        GridPane.setValignment(right, VPos.TOP);
        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("form-scroll");
    }

    static List<String> pagesFor(String role) {
        List<String> list = new java.util.ArrayList<>(List.of("Home"));
        list.addAll(Dashboard.ACCESS.getOrDefault(role, List.of()));
        list.add("Settings");
        return list;
    }

    // A card with a round icon, a title and a hint, then its contents
    VBox section(String icon, String title, String hint, Node... body) {
        HBox head = new HBox(12, UI.badge(icon, 38), Dashboard.cardTitle(title, hint));
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = UI.card(head);
        card.getChildren().addAll(body);
        card.setSpacing(18);
        return card;
    }

    VBox option(CheckBox box, String hint) {
        Label h = UI.label(hint, "muted");
        h.setWrapText(true);
        h.setPadding(new Insets(0, 0, 0, 26));
        return new VBox(3, box, h);
    }

    // A clickable preview of the light or dark theme
    ToggleButton themeTile(String name, boolean dark, ToggleGroup group) {
        Region bar = new Region(), side = new Region(), line1 = new Region(), line2 = new Region(), cardA = new Region();
        bar.getStyleClass().add("mini-bar");
        side.getStyleClass().add("mini-side");
        line1.getStyleClass().add("mini-line");
        line2.getStyleClass().add("mini-line");
        cardA.getStyleClass().add("mini-card");
        bar.setPrefHeight(12);
        side.setPrefWidth(34);
        line1.setPrefSize(60, 6);
        line2.setPrefSize(40, 6);
        line1.setMaxWidth(60);
        line2.setMaxWidth(40);
        VBox main = new VBox(6, line1, line2, cardA);
        main.setPadding(new Insets(8));
        VBox.setVgrow(cardA, Priority.ALWAYS);
        HBox.setHgrow(main, Priority.ALWAYS);
        VBox preview = new VBox(bar, new HBox(side, main));
        VBox.setVgrow(preview.getChildren().get(1), Priority.ALWAYS);
        preview.getStyleClass().addAll("mini", dark ? "mini-dark" : "mini-light");
        preview.setPrefSize(170, 96);
        preview.setMinSize(170, 96);

        Label caption = new Label(name, UI.icon(dark ? "moon" : "sun", 14));
        caption.setGraphicTextGap(8);
        ToggleButton b = new ToggleButton(null, new VBox(10, preview, caption));
        b.getStyleClass().add("theme-tile");
        b.setToggleGroup(group);
        b.setSelected(dark == UI.dark());
        b.setOnAction(e -> { b.setSelected(true); UI.setDark(dark); });
        return b;
    }

    // Updates the strength bar and the checklist as the user types
    void refresh() {
        String pw = fresh.getText();
        int score = pw.isEmpty() ? 0 : 1;
        if (pw.length() >= 6 && pw.matches(".*[A-Za-z].*") && pw.matches(".*\\d.*")) score = 2;
        if (score == 2 && pw.length() >= 10) score = 3;
        if (score == 3 && pw.matches(".*[^A-Za-z0-9].*") && pw.matches(".*[a-z].*") && pw.matches(".*[A-Z].*")) score = 4;
        String[] names = {"", "Weak", "Fair", "Good", "Strong"};
        String[] levels = {"", "level-1", "level-2", "level-3", "level-4"};
        for (int i = 0; i < 4; i++) {
            Node seg = strength.getChildren().get(i);
            seg.getStyleClass().removeAll("level-1", "level-2", "level-3", "level-4");
            if (i < score) seg.getStyleClass().add(levels[score]);
        }
        strengthText.setText(names[score]);

        rules.getChildren().setAll(
                rule("6 to 30 characters", pw.length() >= 6 && pw.length() <= 30),
                rule("At least one letter", pw.matches(".*[A-Za-z].*")),
                rule("At least one number", pw.matches(".*\\d.*")),
                rule("Both new passwords match", !pw.isEmpty() && pw.equals(again.getText())),
                rule("Different from the current one", !pw.isEmpty() && !pw.equals(current.getText())));
    }

    static HBox rule(String text, boolean met) {
        HBox h = new HBox(10, UI.icon(met ? "check" : "close", 14), UI.label(text, "rule-text"));
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().addAll("rule", met ? "met" : "unmet");
        return h;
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
