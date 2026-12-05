package application;

import java.util.List;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings > Password: type the current password, then the new one twice.
// A strength bar and a checklist update as you type; the old password is checked in the database.
public class PasswordView extends GridPane {

    PasswordField current = new PasswordField(), fresh = new PasswordField(), again = new PasswordField();
    Button change = UI.button("Change password", "lock", "primary", "big-button"), clear = UI.button("Clear", null, "big-button");
    Label message = new Label(" "), strengthText = UI.label("", "strength-text");
    HBox strength = new HBox(6);
    VBox rules = new VBox(12);
    int shown;                        // strength level last shown, so only newly lit segments animate
    boolean[] met = new boolean[5];

    PasswordView() {
        // ----- The form -----
        for (int i = 0; i < 4; i++) {
            Region seg = new Region();
            seg.getStyleClass().add("strength-seg");
            seg.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(seg, Priority.ALWAYS);
            strength.getChildren().add(seg);
        }
        HBox strengthRow = new HBox(12, strength, strengthText);
        strengthRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(strength, Priority.ALWAYS);
        strengthText.setMinWidth(60);

        current.setPromptText("Your current password");
        fresh.setPromptText("At least 6 characters, with a letter and a number");
        again.setPromptText("The same new password");
        for (PasswordField f : List.of(current, fresh, again)) f.textProperty().addListener((o, a, b) -> refresh());

        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);
        change.setOnAction(e -> changePassword());
        clear.setOnAction(e -> { current.clear(); fresh.clear(); again.clear(); message.setVisible(false); });
        change.setDefaultButton(true);

        VBox newField = new VBox(8, UI.label("New password", "caption"), UI.withIcon(fresh, "lock"), strengthRow);
        newField.getStyleClass().add("field");
        VBox form = new VBox(20,
                UI.field("Current password", UI.withIcon(current, "lock")),
                newField,
                UI.field("Type the new password again", UI.withIcon(again, "lock")),
                message, new HBox(10, change, clear));

        // Beside it: the rules, and some advice
        VBox rulesBox = new VBox(14, UI.label("Your new password needs", "caption"), rules);
        rulesBox.getStyleClass().add("rules-box");
        VBox tips = new VBox(14,
                tip("shield", "Passwords are stored as a hash, so nobody can read yours, not even an administrator."),
                tip("lock", "Sign-in locks for 30 seconds after 3 wrong tries."),
                tip("staff", "Forgot it? An administrator can set a new one on the Staff page."));
        VBox side = new VBox(20, rulesBox, tips);

        // Side by side when there is room, otherwise the rules go under the form
        setHgap(32);
        setVgap(24);
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 720;
            getChildren().clear();
            getColumnConstraints().clear();
            add(form, 0, 0);
            add(side, wide ? 1 : 0, wide ? 0 : 1);
            for (int i = 0; i < (wide ? 2 : 1); i++) {
                ColumnConstraints c = new ColumnConstraints();
                c.setPercentWidth(wide ? (i == 0 ? 56 : 44) : 100);
                getColumnConstraints().add(c);
            }
        });
        add(form, 0, 0);
        add(side, 1, 0);
        GridPane.setValignment(form, VPos.TOP);
        GridPane.setValignment(side, VPos.TOP);
        refresh();
    }

    static HBox tip(String icon, String text) {
        Label l = UI.label(text, "muted");
        l.setWrapText(true);
        HBox h = new HBox(12, UI.icon(icon, 16), l);
        h.getStyleClass().add("tip");
        h.setAlignment(Pos.TOP_LEFT);
        return h;
    }

    // Updates the strength bar and the checklist as the user types
    void refresh() {
        String pw = fresh.getText();
        int score = pw.isEmpty() ? 0 : 1;
        if (Dashboard.weak(pw) == null) score = 2;
        if (score == 2 && pw.length() >= 10) score = 3;
        if (score == 3 && pw.matches(".*[^A-Za-z0-9].*") && pw.matches(".*[a-z].*") && pw.matches(".*[A-Z].*")) score = 4;
        String[] names = {"", "Weak", "Fair", "Good", "Strong"};
        for (int i = 0; i < 4; i++) {
            Node seg = strength.getChildren().get(i);
            seg.getStyleClass().removeAll("level-1", "level-2", "level-3", "level-4");
            if (i < score) seg.getStyleClass().add("level-" + score);
            if (i >= shown && i < score) Motion.pop(seg);         // a newly lit segment pops in
        }
        if (score != shown && score > 0) Motion.pop(strengthText);
        shown = score;
        strengthText.setText(names[score]);
        String[] texts = {"6 to 30 characters", "At least one letter", "At least one number", "Both new passwords match", "Different from the current one"};
        boolean[] now = {pw.length() >= 6 && pw.length() <= 30, pw.matches(".*[A-Za-z].*"), pw.matches(".*\\d.*"),
                !pw.isEmpty() && pw.equals(again.getText()), !pw.isEmpty() && !pw.equals(current.getText())};
        rules.getChildren().clear();
        for (int i = 0; i < texts.length; i++) {
            HBox r = rule(texts[i], now[i]);
            rules.getChildren().add(r);
            if (now[i] && !met[i]) Motion.bounce(r.getChildren().get(0), 1.6, 300);   // the tick springs in
        }
        met = now;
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
            Motion.pop(message);
        }, e -> fail("Could not change the password: " + e.getMessage()));
    }

    void fail(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-bad");
        message.setVisible(true);
        Motion.pop(message);
        Motion.shake(message);
    }
}
