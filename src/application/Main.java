package application;

import javafx.animation.PauseTransition;
import javafx.application.*;
import javafx.geometry.Pos;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;

// MediConnect: hospital management for Philadelphia Medical Center.
// Start here. It shows the login screen and prepares the database in the background.
public class Main extends Application {

    static Stage stage;                        // the one window, shared by every screen
    static String staffId, staffName;          // who is signed in

    static StackPane root = new StackPane();   // layer 0: the current screen, layer 1: the loading spinner
    static StackPane loader;
    static Label loaderText = new Label();
    static int busy;                           // how many background jobs are running
    static PauseTransition fadeIn = new PauseTransition(Duration.millis(180));

    @Override
    public void start(Stage window) {
        stage = window;

        // Loading spinner. It blocks clicks at once but only becomes visible if the job takes a moment,
        // so quick jobs don't flash.
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(48, 48);
        VBox box = new VBox(12, spinner, loaderText);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("loader-card");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        loader = new StackPane(box);
        loader.getStyleClass().add("loader");
        loader.setVisible(false);
        fadeIn.setOnFinished(e -> loader.setOpacity(1));
        root.getChildren().addAll(new LoginView(), loader);

        Scene scene = new Scene(root, 1200, 760);
        var css = Main.class.getResource("style.css");   // skipped if not found
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        window.getIcons().addAll(UI.icon(16), UI.icon(32), UI.icon(48), UI.icon(128));
        window.setTitle("MediConnect");
        window.setScene(scene);
        window.setMinWidth(760);
        window.setMinHeight(540);
        window.setMaximized(true);
        window.show();
        connect();
    }

    // Makes sure MySQL is running and the tables exist; offers Retry if it isn't
    static void connect() {
        UI.async("Connecting to the database...", () -> { DB.setup(); return true; }, ok -> { }, e -> {
            ButtonType retry = new ButtonType("Retry");
            Alert a = new Alert(Alert.AlertType.ERROR, "Could not connect to MySQL at " + DB.url
                    + "\n\nStart MySQL in the XAMPP Control Panel, then click Retry.\n\nDetails: " + e.getMessage(),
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
        root.getChildren().set(0, screen);
    }

    static void busy(String message) {
        if (loader == null) return;
        loaderText.setText(message);
        if (busy++ == 0) {
            loader.setOpacity(0);
            loader.setVisible(true);
            fadeIn.playFromStart();
        }
    }

    static void done() {
        if (loader == null) return;
        busy = Math.max(0, busy - 1);
        if (busy == 0) {
            fadeIn.stop();
            loader.setVisible(false);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
