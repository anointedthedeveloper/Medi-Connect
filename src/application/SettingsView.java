package application;

import java.math.BigDecimal;
import java.util.List;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Settings: one card with its own menu (Profile, Password, Appearance, Currency, Sign-in, About)
// and the chosen page beside it. Each page is a list of rows: what the setting is on the left, the control on the right.
// Theme, currency and sign-in choices are kept on this computer (UI.prefs).
public class SettingsView extends BorderPane {

    static final String[][] PAGES = {{"Profile", "person"}, {"Password", "lock"}, {"Appearance", "sun"},
            {"Currency", "billing"}, {"Sign-in", "shield"}, {"About", "settings"}};

    ToggleGroup menu = new ToggleGroup();
    VBox nav = new VBox(2);
    FlowPane tabs = new FlowPane(4, 4);
    VBox content = new VBox(18);
    BorderPane card = new BorderPane(content);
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
        nav.getStyleClass().add("settings-nav");
        nav.setPrefWidth(230);
        nav.setMinWidth(230);
        tabs.getStyleClass().add("settings-tabs");
        content.getStyleClass().add("settings-content");
        card.getStyleClass().addAll("card", "settings-card");
        card.setMaxWidth(1100);
        card.setLeft(nav);

        VBox page = new VBox(card);
        page.setPadding(new Insets(0, 28, 28, 28));
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("form-scroll");
        setTop(UI.header("Settings", "Your account and how MediConnect looks on this computer."));
        setCenter(scroll);

        // The menu runs down the left of the card on wide windows, and becomes a row of tabs on narrow ones
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 860;
            List<Node> buttons = menu.getToggles().stream().map(t -> (Node) t).toList();
            if (wide && card.getLeft() == null) { tabs.getChildren().clear(); nav.getChildren().setAll(buttons); card.setTop(null); card.setLeft(nav); }
            if (!wide && card.getLeft() != null) { nav.getChildren().clear(); tabs.getChildren().setAll(buttons); card.setLeft(null); card.setTop(tabs); }
        });
        show(first);
    }

    // Shows one settings page and highlights it in the menu
    void show(String name) {
        for (var t : menu.getToggles()) t.setSelected(((ToggleButton) t).getText().equals(name));
        String hint = switch (name) {
            case "Password" -> "Change the password you sign in with.";
            case "Appearance" -> "Light or dark, and how much things move.";
            case "Currency" -> "How money is shown on bills, receipts and the home page.";
            case "Sign-in" -> "What this computer remembers about you.";
            case "About" -> "The version and where the data is kept.";
            default -> "Who is signed in, and what they can open.";
        };
        Node body = switch (name) {
            case "Password" -> {
                if (password == null) password = new PasswordView();
                VBox wrap = new VBox(password);
                wrap.getStyleClass().add("panel-body");
                yield wrap;
            }
            case "Appearance" -> appearance();
            case "Currency" -> currency();
            case "Sign-in" -> signIn();
            case "About" -> about();
            default -> profile();
        };
        VBox head = new VBox(4, UI.label(name, "panel-title"), UI.label(hint, "muted"));
        content.getChildren().setAll(head, body);
        Motion.enter(body, 40, 0, 10);
    }

    // ----- The pages -----

    Node profile() {
        HBox who = new HBox(16, UI.avatar(Main.staffName, 52),
                new VBox(3, UI.label(Main.staffName, "profile-name"), UI.label(Main.staffRole + "  ·  " + Main.staffId, "muted")));
        who.setAlignment(Pos.CENTER_LEFT);
        who.setPadding(new Insets(6, 0, 18, 0));
        Label pages = UI.label(String.join(", ", pagesFor(Main.staffRole)), "fact");
        pages.setWrapText(true);
        Button change = UI.button("Change password", "lock");
        change.setOnAction(e -> show("Password"));
        return new VBox(who, rows(
                row("Staff ID", "You sign in with this.", UI.label(Main.staffId, "fact")),
                row("Role", "Decides which pages you can open. An administrator can change it.", UI.label(Main.staffRole, "fact")),
                row("Can open", null, pages),
                row("Password", "Use at least 6 characters, with a letter and a number.", change)));
    }

    Node appearance() {
        ToggleGroup theme = new ToggleGroup();
        HBox themes = new HBox(14, themeTile("Light", false, theme), themeTile("Dark", true, theme));
        CheckBox calm = new CheckBox("Reduce motion");
        calm.setSelected(UI.calm());
        calm.selectedProperty().addListener((o, a, on) -> UI.prefs.putBoolean("reduceMotion", on));
        return rows(
                row("Theme", "Dark is easier on the eyes at night. The moon button in the title bar switches it too.", themes),
                row("Motion", "Turns off the sliding sidebar and stops the login slideshow from changing by itself.", calm));
    }

    Node currency() {
        ComboBox<String> pick = new ComboBox<>();
        for (String[] c : UI.CURRENCIES) pick.getItems().add(c[1].trim() + "   " + c[2] + " (" + c[0] + ")");
        int now = 0;
        for (int i = 0; i < UI.CURRENCIES.length; i++) if (UI.CURRENCIES[i][0].equals(UI.currency())) now = i;
        pick.getSelectionModel().select(now);
        pick.setPrefWidth(280);
        Label sample = UI.label(example(), "fact");
        pick.valueProperty().addListener((o, a, v) -> {
            UI.prefs.put("currency", UI.CURRENCIES[pick.getSelectionModel().getSelectedIndex()][0]);
            sample.setText(example());
        });
        boolean admin = "Administrator".equals(Main.staffRole);
        pick.setDisable(!admin);
        return rows(
                row("Currency", admin ? "Only the symbol changes. Amounts are not converted."
                        : "Only an administrator can change this.", pick),
                row("Looks like", "A consultation fee, as shown on bills and receipts.", sample));
    }

    static String example() {
        return UI.money(new BigDecimal("12500.00"));
    }

    Node signIn() {
        CheckBox remember = new CheckBox("Remember my staff ID");
        remember.setSelected(UI.prefs.getBoolean("rememberId", false));
        remember.selectedProperty().addListener((o, a, on) -> {
            UI.prefs.putBoolean("rememberId", on);
            if (on) UI.prefs.put("staffId", Main.staffId);
            else UI.prefs.remove("staffId");
        });
        return rows(
                row("Staff ID", "The login screen fills it in, so you only type your password.", remember),
                row("Password", null, UI.label("Never saved on this computer", "fact")),
                row("Wrong passwords", null, UI.label("Sign-in locks for 30 seconds after 3 wrong tries", "fact")));
    }

    Node about() {
        return rows(
                row("Version", null, UI.label("MediConnect 1.0", "fact")),
                row("Hospital", null, UI.label("Philadelphia Medical Center", "fact")),
                row("Database", null, UI.label(DB.url + DB.name, "fact")),
                row("Java", null, UI.label(System.getProperty("java.version"), "fact")),
                row("JavaFX", null, UI.label(String.valueOf(System.getProperty("javafx.runtime.version")), "fact")));
    }

    // ----- Building blocks -----

    // One setting: its name (and a hint) on the left, the control on the right
    static HBox row(String title, String hint, Node control) {
        VBox text = new VBox(3, UI.label(title, "row-title"));
        if (hint != null) {
            Label h = UI.label(hint, "muted");
            h.setWrapText(true);
            text.getChildren().add(h);
        }
        text.setPrefWidth(300);
        text.setMinWidth(170);
        HBox r = new HBox(36, text, control);
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("setting-row");
        if (control instanceof Region c) HBox.setHgrow(c, Priority.SOMETIMES);
        return r;
    }

    static VBox rows(HBox... rows) {
        VBox v = new VBox(rows);
        v.getStyleClass().add("setting-rows");
        return v;
    }

    static List<String> pagesFor(String role) {
        List<String> list = new java.util.ArrayList<>(List.of("Home"));
        list.addAll(Dashboard.ACCESS.getOrDefault(role, List.of()));
        list.add("Settings");
        return list;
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
        preview.setPrefSize(150, 86);
        preview.setMinSize(150, 86);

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
