package application;

import java.util.List;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings: your profile, change password, light / dark theme, motion, and sign-in options.
// Theme and sign-in choices are kept on this computer (UI.prefs).
public class SettingsView extends ScrollPane {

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

        // ----- Password: it has its own page -----
        Button openPassword = UI.button("Change password", "lock", "primary");
        openPassword.setOnAction(e -> { if (Main.screen() instanceof Dashboard d) d.open("Password"); });
        VBox password = section("lock", "Password", "Change it on its own page, with a strength check as you type.",
                new HBox(openPassword));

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
        VBox left = new VBox(16, appearance, password), right = new VBox(16, signIn, about);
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
                c.setPercentWidth(wide ? 50 : 100);
                columns.getColumnConstraints().add(c);
            }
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
        list.add("Password");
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


}
