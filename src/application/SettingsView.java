package application;

import java.util.List;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings, split into pages with their own menu on the left: Profile, Password, Appearance, Sign-in, About.
// Theme and sign-in choices are kept on this computer (UI.prefs).
public class SettingsView extends BorderPane {

    static final String[][] PAGES = {{"Profile", "person"}, {"Password", "lock"}, {"Appearance", "sun"},
            {"Sign-in", "shield"}, {"About", "settings"}};

    ToggleGroup menu = new ToggleGroup();
    VBox nav = new VBox(4);
    HBox navRow = new HBox(4);
    VBox panel = new VBox(22);
    ScrollPane scroll = new ScrollPane(panel);
    PasswordView password;            // made when the Password page is first opened

    SettingsView() { this("Profile"); }

    SettingsView(String first) {
        for (String[] p : PAGES) {
            ToggleButton b = new ToggleButton(p[0], UI.icon(p[1], 16));
            b.setGraphicTextGap(10);
            b.getStyleClass().add("subnav");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setToggleGroup(menu);
            b.setOnAction(e -> show(p[0]));
            nav.getChildren().add(b);
        }
        nav.getStyleClass().add("subnav-list");
        nav.setPrefWidth(220);
        nav.setMinWidth(220);
        navRow.getStyleClass().add("subnav-row");

        panel.getStyleClass().addAll("card", "settings-panel");
        panel.setMaxWidth(980);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("form-scroll");

        setTop(UI.header("Settings", "Your account and how MediConnect looks on this computer."));
        setCenter(scroll);
        // Menu on the left on wide windows, a row of tabs above the page on narrow ones
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 900;
            if (wide && getLeft() != nav) {
                navRow.getChildren().clear();
                nav.getChildren().setAll(menu.getToggles().stream().map(t -> (Node) t).toList());
                setLeft(nav);
                setTop(UI.header("Settings", "Your account and how MediConnect looks on this computer."));
            } else if (!wide && getLeft() == nav) {
                setLeft(null);
                navRow.getChildren().setAll(menu.getToggles().stream().map(t -> (Node) t).toList());
                setTop(new VBox(UI.header("Settings", "Your account and how MediConnect looks on this computer."), navRow));
            }
        });
        setLeft(nav);
        BorderPane.setMargin(nav, new Insets(0, 0, 28, 28));
        scroll.setPadding(new Insets(0, 28, 28, 20));
        show(first);
    }

    // Shows one settings page and highlights it in the menu
    void show(String name) {
        for (var t : menu.getToggles()) t.setSelected(((ToggleButton) t).getText().equals(name));
        String[] head = switch (name) {
            case "Password" -> new String[]{"Password", "Change the password you sign in with."};
            case "Appearance" -> new String[]{"Appearance", "Light or dark, and how much things move."};
            case "Sign-in" -> new String[]{"Sign-in", "What this computer remembers about you."};
            case "About" -> new String[]{"About", "The version and where the data is kept."};
            default -> new String[]{"Profile", "Who is signed in, and what they can open."};
        };
        Label title = UI.label(head[0], "panel-title"), hint = UI.label(head[1], "muted");
        Node body = switch (name) {
            case "Password" -> password == null ? (password = new PasswordView()) : password;
            case "Appearance" -> appearance();
            case "Sign-in" -> signIn();
            case "About" -> about();
            default -> profile();
        };
        panel.getChildren().setAll(new VBox(4, title, hint), new Separator(), body);
        scroll.setVvalue(0);
    }

    Node profile() {
        HBox who = new HBox(16, UI.avatar(Main.staffName, 56),
                new VBox(3, UI.label(Main.staffName, "profile-name"), UI.label(Main.staffRole + "  ·  Staff ID " + Main.staffId, "muted")));
        who.setAlignment(Pos.CENTER_LEFT);
        Label pages = UI.label(String.join(", ", pagesFor(Main.staffRole)), "fact");
        pages.setWrapText(true);
        GridPane facts = facts(new String[][]{{"Full name", Main.staffName}, {"Staff ID", Main.staffId}, {"Role", Main.staffRole}});
        facts.addRow(3, UI.label("Can open", "muted"), pages);
        Hyperlink change = new Hyperlink("Change your password");
        change.setOnAction(e -> show("Password"));
        return new VBox(24, who, facts, change);
    }

    Node appearance() {
        ToggleGroup theme = new ToggleGroup();
        HBox themes = new HBox(14, themeTile("Light", false, theme), themeTile("Dark", true, theme));
        CheckBox calm = new CheckBox("Reduce motion");
        calm.setSelected(UI.calm());
        calm.selectedProperty().addListener((o, a, on) -> UI.prefs.putBoolean("reduceMotion", on));
        return new VBox(22, UI.field("Theme", themes), new Separator(),
                option(calm, "Turns off the sliding sidebar and stops the login slideshow from changing by itself."));
    }

    Node signIn() {
        CheckBox remember = new CheckBox("Remember my staff ID on this computer");
        remember.setSelected(UI.prefs.getBoolean("rememberId", false));
        remember.selectedProperty().addListener((o, a, on) -> {
            UI.prefs.putBoolean("rememberId", on);
            if (on) UI.prefs.put("staffId", Main.staffId);
            else UI.prefs.remove("staffId");
        });
        return new VBox(18, option(remember, "The login screen fills in your staff ID, so you only type your password."),
                UI.label("Your password is never saved on this computer.", "muted"));
    }

    Node about() {
        return facts(new String[][]{{"Version", "MediConnect 1.0"}, {"Hospital", "Philadelphia Medical Center"},
                {"Database", DB.url + DB.NAME}, {"Java", System.getProperty("java.version")},
                {"JavaFX", String.valueOf(System.getProperty("javafx.runtime.version"))}});
    }

    // Two columns of label and value
    static GridPane facts(String[][] rows) {
        GridPane g = new GridPane(32, 14);
        for (int i = 0; i < rows.length; i++) g.addRow(i, UI.label(rows[i][0], "muted"), UI.label(rows[i][1], "fact"));
        ColumnConstraints c = new ColumnConstraints(110);
        g.getColumnConstraints().addAll(c, new ColumnConstraints());
        return g;
    }

    static List<String> pagesFor(String role) {
        List<String> list = new java.util.ArrayList<>(List.of("Home"));
        list.addAll(Dashboard.ACCESS.getOrDefault(role, List.of()));
        list.add("Settings");
        return list;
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
