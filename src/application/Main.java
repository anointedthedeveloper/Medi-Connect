package application;

import javafx.animation.FadeTransition;
import javafx.application.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.util.Duration;

// MediConnect: hospital management for Philadelphia Medical Center.
// Start here. It builds the window (with a navy title bar), shows the login screen
// and prepares the database in the background.
public class Main extends Application {

    static Stage stage;                          // the one window, shared by every screen
    static String staffId, staffName, staffRole; // who is signed in

    static BorderPane root = new BorderPane();   // top: title bar, centre: content
    static StackPane content = new StackPane();  // layer 0: the current screen, layer 1: the loading spinner
    static StackPane loader;
    static Label loaderText = new Label(), pageTitle = UI.label("", "bar-title");
    static HBox user = new HBox(8), rail = new HBox(), brand;
    static HeaderBar bar;
    static Button menu = new Button();            // the three-line button that folds the sidebar
    static Button mode = new Button();            // sun / moon: light or dark theme
    static Runnable onMenu;                       // set by the dashboard
    static int busy, spinning;                   // background jobs running, and how many of them show the spinner
    static FadeTransition fadeIn;               // the spinner fades in, and only if a job takes a moment

    @Override
    public void start(Stage window) {
        stage = window;

        // Title bar: our own navy bar with the real Windows minimise / maximise / close buttons (JavaFX 27)
        window.initStyle(StageStyle.EXTENDED);
        HeaderBar.setSystemColorScheme(window, ColorScheme.DARK);   // white window buttons on navy
        HeaderBar.setSystemButtonHeight(window, 44);
        menu.setGraphic(UI.icon("menu", 18));
        menu.getStyleClass().add("bar-button");
        menu.setTooltip(new Tooltip("Show or hide the menu"));
        menu.setOnAction(e -> { if (onMenu != null) onMenu.run(); });
        menu.managedProperty().bind(menu.visibleProperty());
        menu.setVisible(false);                   // only after sign-in
        brand = UI.brand(24, "bar-brand");
        brand.managedProperty().bind(brand.visibleProperty());
        rail = new HBox(6, menu, brand);
        rail.setAlignment(Pos.CENTER_LEFT);
        rail.setPadding(new Insets(0, 0, 0, 12));
        rail.setMinWidth(Region.USE_PREF_SIZE);
        rail.setPrefWidth(240);
        mode.getStyleClass().add("bar-button");
        mode.setOnAction(e -> UI.setDark(!UI.dark()));
        themeButton();
        HBox right = new HBox(10, mode, user);
        right.setAlignment(Pos.CENTER_RIGHT);
        user.setAlignment(Pos.CENTER_RIGHT);
        bar = new HeaderBar(rail, pageTitle, right);
        HeaderBar.setAlignment(pageTitle, Pos.CENTER_LEFT);
        HeaderBar.setMargin(pageTitle, new Insets(0, 0, 0, 28));
        HeaderBar.setMargin(right, new Insets(0, 14, 0, 0));
        bar.getStyleClass().add("title-bar");
        bar.setPrefHeight(44);
        bar.setMaxHeight(44);

        // Loading spinner. It blocks clicks at once but only becomes visible if the job takes a moment.
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(46, 46);
        VBox box = new VBox(12, spinner, loaderText);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("loader-card");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        loader = new StackPane(box);
        loader.getStyleClass().add("loader");
        loader.setVisible(false);
        fadeIn = new FadeTransition(Duration.millis(200), loader);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        fadeIn.setDelay(Duration.millis(180));

        // The title bar floats over the top of the screen. After sign-in the screen starts below it;
        // on the login screen the photo and the form run up under a see-through bar.
        content.getChildren().addAll(new LoginView(), loader);
        StackPane frame = new StackPane(content, bar);
        StackPane.setAlignment(bar, Pos.TOP_CENTER);
        root.setCenter(frame);
        UI.theme(root);
        show(screen());

        Scene scene = new Scene(root, 1280, 800);
        var css = Main.class.getResource("style.css");   // skipped if not found
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        window.getIcons().addAll(UI.logo(16), UI.logo(32), UI.logo(48), UI.logo(128));
        window.setTitle("MediConnect");
        window.setScene(scene);
        Motion.focusGlow(scene);
        window.setMinWidth(780);
        window.setMinHeight(560);
        // Open maximised. Un-maximising gives a normal window in the middle of the screen
        // (Windows sometimes hands back a window bigger than the screen, so it is resized to fit).
        normalSize();
        window.setMaximized(true);
        window.show();
        window.maximizedProperty().addListener((o, was, max) -> { if (!max) Platform.runLater(Main::normalSize); });
        connect();
    }

    // A comfortable normal (not maximised) size: at most 1280 x 800 and never bigger than the screen
    static void normalSize() {
        Rectangle2D area = Screen.getPrimary().getVisualBounds();
        double w = Math.min(1280, area.getWidth() * 0.85), h = Math.min(800, area.getHeight() * 0.85);
        if (stage.isShowing() && stage.getWidth() <= area.getWidth() && stage.getHeight() <= area.getHeight()) return;
        stage.setWidth(w);
        stage.setHeight(h);
        stage.setX(area.getMinX() + (area.getWidth() - w) / 2);
        stage.setY(area.getMinY() + (area.getHeight() - h) / 2);
    }

    // Makes sure MySQL is running and the tables exist; offers Retry if it isn't
    static void connect() {
        UI.async("Connecting to the database...", () -> { DB.setup(); return true; }, ok -> { }, e -> {
            ButtonType retry = new ButtonType("Retry");
            Alert a = new Alert(Alert.AlertType.ERROR, "Could not connect to MySQL at " + DB.url + DB.name
                    + "\n\nStart MySQL in the XAMPP Control Panel (or check db.properties if the database is hosted), then click Retry.\n\nDetails: " + e.getMessage(),
                    retry, ButtonType.CLOSE);
            a.setTitle("MediConnect");
            a.setHeaderText("Database not available");
            a.initOwner(stage);
            UI.style(a);
            if (a.showAndWait().orElse(ButtonType.CLOSE) == retry) connect();
            else Platform.exit();
        });
    }

    // Swaps the whole window to another screen (login, dashboard)
    static void show(Parent screen) {
        content.getChildren().set(0, screen);
        if (!(screen instanceof LoginView)) Motion.enter(screen, 0, 0, 0);   // the dashboard fades in after sign-in
        boolean login = screen instanceof LoginView;
        menu.setVisible(!login);
        StackPane.setMargin(content, login ? Insets.EMPTY : new Insets(44, 0, 0, 0));
        root.getStyleClass().remove("login");
        if (login) root.getStyleClass().add("login");
        windowButtons();
        // A bigger logo and name on the login screen, where the title bar has nothing else to show
        Color teal = Color.web(UI.TEAL);
        ((ImageView) brand.getChildren().get(0)).setImage(UI.logo(login ? 34 : 24, Color.WHITE, teal));
        rail.setPadding(new Insets(0, 0, 0, login ? 22 : 12));
        if (login) {
            setPage("");
            user.getChildren().clear();
            brand.setVisible(true);
            onMenu = null;
            setRail(240);
        }
    }

    static Parent screen() {
        return (Parent) content.getChildren().get(0);
    }

    // Title bar: the open page's name, and who is signed in
    static void setPage(String name) {
        pageTitle.setText(name);
    }

    // Windows' own minimise / maximise / close buttons: dark ones over the white login form, white ones on teal
    static void windowButtons() {
        boolean onWhite = root.getStyleClass().contains("login") && !UI.dark();
        HeaderBar.setSystemColorScheme(stage, onWhite ? ColorScheme.LIGHT : ColorScheme.DARK);
    }

    static void themeButton() {
        mode.setGraphic(UI.icon(UI.dark() ? "sun" : "moon", 17));
        mode.setTooltip(new Tooltip(UI.dark() ? "Switch to light mode" : "Switch to dark mode"));
    }

    static void setUser(String name, String id) {
        VBox text = new VBox(0, UI.label(name, "bar-user"), UI.label(staffRole + "  ·  " + id, "bar-sub"));
        text.setAlignment(Pos.CENTER_RIGHT);
        user.getChildren().setAll(text, UI.avatar(name, 30));
    }

    // Keeps the brand area of the title bar as wide as the sidebar below it.
    // When the sidebar is folded to icons, only the menu button is left in that area.
    static void setRail(double width) {
        rail.setPrefWidth(width);
        brand.setVisible(width > 120);
    }

    // message null: a quiet job (a page's first load) that shows skeleton shapes instead of the spinner
    static void busy(String message) {
        busy++;
        if (loader == null || message == null) return;
        loaderText.setText(message);
        if (spinning++ == 0) {
            loader.setOpacity(0);
            loader.setVisible(true);
            fadeIn.playFromStart();
        }
    }

    static void done(boolean quiet) {
        busy = Math.max(0, busy - 1);
        if (loader == null || quiet) return;
        spinning = Math.max(0, spinning - 1);
        if (spinning == 0) {
            fadeIn.stop();
            loader.setVisible(false);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
