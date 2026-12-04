package application;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

// Staff login. Checks the staff ID format, compares the password hash with the Staff table,
// and locks the form for 30 seconds after 3 wrong attempts.
public class LoginView extends HBox {

    TextField id = new TextField();
    PasswordField password = new PasswordField();
    Button signIn = new Button("Sign in");
    Label message = new Label(" ");
    int failed;

    LoginView() {
        // Left: green panel with the name (hidden on narrow windows)
        Label tag = UI.label("PHILADELPHIA MEDICAL CENTER", "muted");
        Label about = UI.label("Doctors, patients, visits and billing\nin one place.", "muted");
        about.setLineSpacing(6);
        VBox side = new VBox(18, tag, UI.brand(56, "hero"), about);
        side.getStyleClass().add("side");
        side.setAlignment(Pos.CENTER_LEFT);
        side.setPadding(new Insets(60));

        // Right: the form
        id.setPromptText("e.g. S001");
        password.setPromptText("Password");
        signIn.getStyleClass().add("primary");
        signIn.setDefaultButton(true);              // Enter signs in
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> signIn());
        message.setWrapText(true);
        message.getStyleClass().add("bad");

        HBox smallBrand = UI.brand(34, "brand-dark");     // shown above the form when the side panel is hidden
        VBox form = new VBox(12, smallBrand, UI.label("Staff sign in", "page-title"), UI.field("Staff ID", id),
                UI.field("Password", password), signIn, message);
        form.setMaxWidth(360);
        form.setAlignment(Pos.CENTER_LEFT);
        StackPane right = new StackPane(form);
        right.setPadding(new Insets(24));
        HBox.setHgrow(right, Priority.ALWAYS);

        getChildren().addAll(side, right);

        // Responsive: the side panel takes 40% of the width, and disappears below 900 px
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 900;
            side.setVisible(wide);
            side.setManaged(wide);
            smallBrand.setVisible(!wide);
            smallBrand.setManaged(!wide);
            side.setPrefWidth(Math.min(600, w.doubleValue() * 0.4));
        });
        Platform.runLater(id::requestFocus);
    }

    void signIn() {
        String user = id.getText().trim().toUpperCase(), pw = password.getText();
        if (user.isEmpty() || pw.isEmpty()) {
            message.setText("Enter your staff ID and password.");
            return;
        }
        if (!user.matches("[A-Z]\\d{3}")) {
            message.setText("A staff ID is one letter and three digits, like S001.");
            return;
        }
        UI.async("Signing in...", () -> DB.value("SELECT StaffName FROM Staff WHERE StaffID = ? AND Password = ?", user, DB.hash(user, pw)),
            name -> {
                if (name != null) {
                    Main.staffId = user;
                    Main.staffName = name;
                    Main.show(new Dashboard());
                    return;
                }
                failed++;
                password.clear();
                if (failed >= 3) lock();
                else message.setText("Wrong staff ID or password. " + (3 - failed) + (failed == 2 ? " try" : " tries") + " left.");
            },
            e -> message.setText("Can't reach the database. Is MySQL running in XAMPP?"));
    }

    // Too many wrong passwords: wait 30 seconds
    void lock() {
        int[] left = {30};
        signIn.setDisable(true);
        message.setText("Too many wrong attempts. Try again in 30 s.");
        Timeline countdown = new Timeline(new KeyFrame(Duration.seconds(1), e ->
                message.setText("Too many wrong attempts. Try again in " + --left[0] + " s.")));
        countdown.setCycleCount(30);
        countdown.setOnFinished(e -> {
            failed = 0;
            signIn.setDisable(false);
            message.setText(" ");
        });
        countdown.play();
    }
}
