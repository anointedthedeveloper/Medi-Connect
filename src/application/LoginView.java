package application;

import java.util.List;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

// Staff login: a slideshow about the app on the left, the sign-in form on the right.
// Checks the staff ID format, compares the password hash with the Staff table,
// and locks the form for 30 seconds after 3 wrong attempts.
public class LoginView extends HBox {

    TextField id = new TextField();
    PasswordField password = new PasswordField();
    TextField visiblePassword = new TextField();       // shown instead of the dots when "show password" is on
    Button signIn = new Button("Sign in");
    Label message = new Label("");
    int failed;

    LoginView() {
        Slideshow slides = new Slideshow();

        // ----- Form -----
        id.setPromptText("Staff ID, e.g. S001");
        password.setPromptText("Password");
        visiblePassword.setPromptText("Password");
        visiblePassword.textProperty().bindBidirectional(password.textProperty());

        ToggleButton eye = new ToggleButton(null, UI.icon("eye", 16));
        eye.getStyleClass().add("eye");
        eye.setFocusTraversable(false);
        StackPane passwordBox = new StackPane(UI.withIcon(password, "lock"), UI.withIcon(visiblePassword, "lock"), eye);
        StackPane.setAlignment(eye, Pos.CENTER_RIGHT);
        StackPane.setMargin(eye, new Insets(0, 6, 0, 0));
        show(passwordBox.getChildren().get(1), false);
        eye.selectedProperty().addListener((o, a, on) -> {
            show(passwordBox.getChildren().get(0), !on);
            show(passwordBox.getChildren().get(1), on);
        });

        signIn.getStyleClass().addAll("primary", "big-button");
        signIn.setDefaultButton(true);              // Enter signs in
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> signIn());
        message.setWrapText(true);
        message.getStyleClass().add("alert-bad");
        message.visibleProperty().bind(message.textProperty().isNotEmpty());
        message.managedProperty().bind(message.visibleProperty());

        HBox smallBrand = UI.brand(34, "brand-dark");     // shown above the form when the slideshow is hidden
        VBox form = new VBox(16,
                smallBrand,
                new VBox(6, UI.label("Welcome back", "login-title"), UI.label("Sign in with your staff ID to continue.", "muted")),
                UI.field("Staff ID", UI.withIcon(id, "person")),
                UI.field("Password", passwordBox),
                message, signIn);
        form.setMaxWidth(380);
        form.setAlignment(Pos.CENTER_LEFT);

        Label footer = UI.label("Philadelphia Medical Center  ·  MediConnect 1.0", "muted");
        VBox right = new VBox(UI.grow(), form, UI.grow(), footer);
        right.setAlignment(Pos.CENTER);
        right.setPadding(new Insets(32));
        right.getStyleClass().add("login-form");
        HBox.setHgrow(right, Priority.ALWAYS);

        getChildren().addAll(slides, right);

        // Responsive: the slideshow takes 55% of the width, and is hidden below 960 px
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 960;
            show(slides, wide);
            show(smallBrand, !wide);
            slides.setPrefWidth(w.doubleValue() * 0.55);
        });
        Platform.runLater(id::requestFocus);
    }

    static void show(Node n, boolean on) {
        n.setVisible(on);
        n.setManaged(on);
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
        message.setText("");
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
            message.setText("");
        });
        countdown.play();
    }

    // ---------- Slideshow ----------

    // Four slides that change every 5 seconds (paused while the mouse is over them). Click a dot to jump.
    static class Slideshow extends StackPane {

        record Slide(String title, String text, Node art) { }

        List<Slide> slides = List.of(
            new Slide("Every patient, one record.",
                "Registration, medical history and follow-up visits, kept together and easy to find.", patientCard()),
            new Slide("Visits without the paperwork.",
                "Doctor, diagnosis and charges recorded in seconds. Follow-ups are numbered for you.", visitCard()),
            new Slide("Billing that adds up.",
                "Balances worked out from every visit, part payments allowed, receipts ready to print.", billCard()),
            new Slide("Private by design.",
                "Passwords are stored as hashes, sign-in locks after repeated failures, and every query is parameterised.", securityCard()));

        StackPane holder = new StackPane();
        HBox dots = new HBox(8);
        int index = -1;
        Timeline timer = new Timeline(new KeyFrame(Duration.seconds(5), e -> show((index + 1) % 4)));

        Slideshow() {
            getStyleClass().add("slideshow");
            setMinWidth(0);

            // Soft decorative circles in the background
            Pane deco = new Pane();
            deco.setMouseTransparent(true);
            Circle big = ring(260), small = ring(140), dot = ring(70);
            big.centerXProperty().bind(widthProperty().multiply(0.92));
            big.setCenterY(90);
            small.setCenterX(40);
            small.centerYProperty().bind(heightProperty().subtract(60));
            dot.centerXProperty().bind(widthProperty().multiply(0.78));
            dot.centerYProperty().bind(heightProperty().multiply(0.72));
            deco.getChildren().addAll(big, small, dot);
            setClip(new javafx.scene.shape.Rectangle());
            ((javafx.scene.shape.Rectangle) getClip()).widthProperty().bind(widthProperty());
            ((javafx.scene.shape.Rectangle) getClip()).heightProperty().bind(heightProperty());

            for (int i = 0; i < slides.size(); i++) {
                int k = i;
                Button d = new Button();
                d.getStyleClass().add("dot");
                d.setOnAction(e -> { show(k); timer.playFromStart(); });
                dots.getChildren().add(d);
            }

            Label place = UI.label("PHILADELPHIA MEDICAL CENTER", "slide-tag");
            VBox body = new VBox(place, UI.grow(), holder, UI.grow(), dots);
            body.setPadding(new Insets(44, 56, 44, 56));
            holder.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(deco, body);

            timer.setCycleCount(Animation.INDEFINITE);
            setOnMouseEntered(e -> timer.pause());
            setOnMouseExited(e -> timer.play());
            sceneProperty().addListener((o, a, s) -> { if (s == null) timer.stop(); });   // stop after login
            show(0);
            timer.play();
        }

        Circle ring(double r) {
            Circle c = new Circle(r, Color.TRANSPARENT);
            c.setStroke(Color.web("#ffffff", 0.07));
            c.setStrokeWidth(r * 0.35);
            return c;
        }

        void show(int i) {
            if (i == index) return;
            index = i;
            Slide s = slides.get(i);
            Label title = UI.label(s.title(), "slide-title"), text = UI.label(s.text(), "slide-text");
            title.setWrapText(true);
            text.setWrapText(true);
            VBox view = new VBox(30, s.art(), new VBox(12, title, text));
            view.setMaxWidth(520);
            view.setAlignment(Pos.CENTER_LEFT);

            // Old slide fades out, new one slides in from the right
            for (Node old : List.copyOf(holder.getChildren())) {
                FadeTransition out = new FadeTransition(Duration.millis(250), old);
                out.setToValue(0);
                out.setOnFinished(e -> holder.getChildren().remove(old));
                out.play();
            }
            view.setOpacity(0);
            view.setTranslateX(40);
            holder.getChildren().add(view);
            FadeTransition in = new FadeTransition(Duration.millis(500), view);
            in.setToValue(1);
            TranslateTransition move = new TranslateTransition(Duration.millis(500), view);
            move.setToX(0);
            move.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(in, move).play();

            for (int k = 0; k < dots.getChildren().size(); k++) {
                Node d = dots.getChildren().get(k);
                d.getStyleClass().remove("active");
                if (k == i) d.getStyleClass().add("active");
            }
        }

        // ----- The little cards shown on each slide -----

        static VBox mock(Node... rows) {
            VBox card = new VBox(12, rows);
            card.getStyleClass().add("mock-card");
            card.setMaxWidth(400);
            card.setPrefWidth(400);
            return card;
        }

        static HBox row(String left, String right) {
            HBox h = new HBox(UI.label(left, "muted"), UI.grow(), UI.label(right, "mock-strong"));
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }

        static Label chip(String text) {
            return UI.label(text, "chip");
        }

        static Node patientCard() {
            HBox who = new HBox(14, UI.avatar("John Carter", 48),
                    new VBox(2, UI.label("John Carter", "mock-title"), UI.label("P001  ·  45 years  ·  Male", "muted")));
            who.setAlignment(Pos.CENTER_LEFT);
            return mock(who, new Separator(), new HBox(8, chip("O+ blood"), chip("Cardiology"), chip("3 visits")),
                    row("Last visit", "Today, Dr. Kemi Adams"), row("Balance due", "$210.00"));
        }

        static Node visitCard() {
            HBox top = new HBox(12, UI.badge("visits", 42), new VBox(2, UI.label("Visit V008", "mock-title"), UI.label("Follow-up  ·  2nd visit", "muted")),
                    UI.grow(), chip("Today"));
            top.setAlignment(Pos.CENTER_LEFT);
            return mock(top, new Separator(), row("Patient", "Chidi Eze"), row("Doctor", "Dr. James Miller"),
                    row("Diagnosis", "Infection has cleared"), row("Consultation fee", "$50.00"));
        }

        static Node billCard() {
            Label pay = UI.label("Generate bill", "mock-button");
            pay.setMaxWidth(Double.MAX_VALUE);
            return mock(UI.label("Balance due", "muted"), UI.label("$210.00", "mock-amount"),
                    row("Total charges", "$440.00"), row("Already paid", "$230.00"), pay);
        }

        static Node securityCard() {
            HBox top = new HBox(12, UI.badge("shield", 46), new VBox(2, UI.label("Protected access", "mock-title"), UI.label("Staff only", "muted")));
            top.setAlignment(Pos.CENTER_LEFT);
            return mock(top, new Separator(), check("Passwords hashed with SHA-256"),
                    check("Locks for 30 s after 3 wrong tries"), check("Every query uses PreparedStatement"));
        }

        static HBox check(String text) {
            HBox h = new HBox(10, UI.icon("check", 16), UI.label(text, "mock-strong"));
            h.getStyleClass().add("check-row");
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }
    }
}
