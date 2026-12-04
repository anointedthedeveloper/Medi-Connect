package application;

import javafx.application.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;

// MediConnect: hospital management for Philadelphia Medical Center.
// Start here. It prepares the database, then shows the login screen.
public class Main extends Application {

    static Stage stage;                    // the one window, shared by every screen
    static String staffId, staffName;      // who is signed in

    @Override
    public void start(Stage window) {
        stage = window;

        // Make sure MySQL is running and the tables exist; offer Retry if it isn't
        ButtonType retry = new ButtonType("Retry");
        while (true) {
            try {
                DB.setup();
                break;
            } catch (Exception e) {
                Alert a = new Alert(Alert.AlertType.ERROR, "Could not connect to MySQL at " + DB.url
                        + "\n\nStart MySQL in the XAMPP Control Panel, then click Retry.\n\nDetails: " + e.getMessage(),
                        retry, ButtonType.CLOSE);
                a.setTitle("MediConnect");
                a.setHeaderText("Database not available");
                if (a.showAndWait().orElse(ButtonType.CLOSE) != retry) {
                    Platform.exit();
                    return;
                }
            }
        }

        Scene scene = new Scene(new LoginView(), 1200, 760);
        var css = Main.class.getResource("style.css");   // skipped if not found
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        window.setTitle("MediConnect");
        window.setScene(scene);
        window.setMaximized(true);
        window.show();
    }

    // Swaps the whole window to another screen (login, dashboard)
    static void show(Parent screen) {
        stage.getScene().setRoot(screen);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
