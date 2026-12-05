package application;

import java.util.List;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.image.*;
import javafx.scene.input.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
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
    CheckBox remember = new CheckBox("Remember my staff ID");
    HBox caps = new HBox(6, UI.icon("warning", 14), UI.label("Caps Lock is on", "caps-text"));
    int failed;
    VBox fields;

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
            Motion.bounce(eye.getGraphic(), 1.25, 220);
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

        // Caps Lock warning under the password, only while typing a password
        caps.getStyleClass().add("caps");
        caps.setAlignment(Pos.CENTER_LEFT);
        caps.managedProperty().bind(caps.visibleProperty());
        caps.setVisible(false);
        addEventFilter(KeyEvent.KEY_RELEASED, e -> checkCaps());
        password.focusedProperty().addListener((o, a, f) -> checkCaps());
        visiblePassword.focusedProperty().addListener((o, a, f) -> checkCaps());

        // Remember me: only the staff ID is kept on this computer, never the password
        boolean saved = UI.prefs.getBoolean("rememberId", false);
        remember.setSelected(saved);
        if (saved) id.setText(UI.prefs.get("staffId", ""));
        Hyperlink forgot = new Hyperlink("Forgot password?");
        forgot.setOnAction(e -> UI.info("Ask an administrator to reset it.\n\nThey can set a new password on the Staff page."));
        HBox options = new HBox(remember, UI.grow(), forgot);
        options.setAlignment(Pos.CENTER_LEFT);

        HBox smallBrand = UI.brand(34, "brand-dark");     // shown above the form when the slideshow is hidden
        Label subtitle = UI.label("Sign in with your staff ID to open MediConnect.", "login-subtitle");
        subtitle.setWrapText(true);
        VBox heading = new VBox(8, UI.label("Welcome back", "login-title"), subtitle);
        VBox passwordField = new VBox(6, UI.label("Password", "caption"), passwordBox, caps);
        passwordField.getStyleClass().add("field");
        fields = new VBox(18,
                UI.field("Staff ID", UI.withIcon(id, "person")),
                passwordField,
                options);
        HBox note = new HBox(10, UI.icon("shield", 16), wrapped("Accounts are created by an administrator. "
                + "Your password is never stored on this computer."));
        note.getStyleClass().add("login-note");
        note.setAlignment(Pos.TOP_LEFT);
        VBox form = new VBox(28, smallBrand, heading, fields, new VBox(14, message, signIn), note);
        form.getStyleClass().add("login-box");
        form.setMaxWidth(400);
        form.setAlignment(Pos.CENTER_LEFT);

        Label footer = UI.label("© Philadelphia Medical Center  ·  MediConnect 1.0", "login-footer");
        VBox right = new VBox(UI.grow(), form, UI.grow(), footer);
        right.setAlignment(Pos.CENTER);
        right.setPadding(new Insets(72, 40, 28, 40));     // the top clears the title bar, which floats over this screen
        right.getStyleClass().add("login-form");
        HBox.setHgrow(right, Priority.ALWAYS);

        getChildren().addAll(slides, right);
        Motion.stagger(form.getChildren(), 120, 70, 0, 16);      // the form settles in, piece by piece

        // Responsive: the slideshow takes half the width, and is hidden below 960 px
        widthProperty().addListener((o, a, w) -> {
            boolean wide = w.doubleValue() >= 960;
            show(slides, wide);
            show(smallBrand, !wide);
            if (Main.brand != null) Main.brand.setVisible(wide);     // the title bar's white brand needs the photo behind it
            slides.setPrefWidth(w.doubleValue() * 0.5);
        });
        Platform.runLater(() -> (id.getText().isEmpty() ? id : password).requestFocus());
        message.textProperty().addListener((o, a, t) -> { if (!t.isEmpty()) Motion.pop(message); });
    }

    static Label wrapped(String text) {
        Label l = UI.label(text, "muted");
        l.setWrapText(true);
        return l;
    }

    void checkCaps() {
        boolean typing = password.isFocused() || visiblePassword.isFocused();
        boolean on = typing && Platform.isKeyLocked(KeyCode.CAPS).orElse(false);
        if (on && !caps.isVisible()) Motion.pop(caps);
        caps.setVisible(on);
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
        UI.async("Signing in...", () -> DB.query("SELECT StaffName, Role FROM Staff WHERE StaffID = ? AND Password = ?", user, DB.hash(user, pw)).rows(),
            rows -> {
                if (!rows.isEmpty()) {
                    Main.staffId = user;
                    Main.staffName = rows.get(0)[0];
                    Main.staffRole = rows.get(0)[1];
                    UI.prefs.putBoolean("rememberId", remember.isSelected());
                    if (remember.isSelected()) UI.prefs.put("staffId", user);
                    else UI.prefs.remove("staffId");
                    Main.show(new Dashboard());
                    return;
                }
                failed++;
                password.clear();
                Motion.shake(fields);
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

    // Four slides that cross-fade every 6 seconds (paused while the mouse is over them; off with "Reduce motion").
    // Each slide shows a photo from src/application/slides (1.jpg to 4.jpg) with the text over it.
    // If a photo is missing, the slide shows a small preview card on plain navy instead.
    static class Slideshow extends StackPane {

        record Slide(String title, String text, String photo, double focus, Node art) { }   // focus: 0 = keep the left of the photo in view, 1 = the right

        List<Slide> slides = List.of(
            new Slide("Every patient, one record.",
                "Registration, medical history and follow-up visits, kept together and easy to find.", "1.jpg", 0.5, patientCard()),
            new Slide("Visits without the paperwork.",
                "Doctor, diagnosis and charges recorded in seconds. Follow-ups are numbered for you.", "2.jpg", 0.5, visitCard()),
            new Slide("Billing that adds up.",
                "Balances worked out from every visit, part payments allowed, receipts ready to print.", "3.jpg", 0.5, billCard()),
            new Slide("Private by design.",
                "Passwords are stored as hashes, sign-in locks after repeated failures, and each role sees only what it needs.", "4.jpg", 0.72, securityCard()));

        StackPane photos = new StackPane(), holder = new StackPane();
        Region above = new Region(), below = new Region();     // equal space above and below keeps the slide centred
        HBox dots = new HBox(8);
        int index = -1;
        // Waits 6 seconds, moves on, then starts waiting again. A one-off pause never "catches up" with
        // missed slides after the screen has been asleep (a repeating Timeline does, hundreds at once).
        PauseTransition timer = new PauseTransition(Duration.seconds(6));
        static final java.util.Map<String, Image> PHOTOS = new java.util.HashMap<>();   // each photo is loaded once

        Slideshow() {
            getStyleClass().add("slideshow");
            setMinWidth(0);
            Region scrim = new Region();                  // darkens the bottom of the photo so the text stays readable
            scrim.getStyleClass().add("scrim");
            scrim.setMouseTransparent(true);

            for (int i = 0; i < slides.size(); i++) {
                int k = i;
                Button d = new Button();
                d.getStyleClass().add("dot");
                d.setAccessibleText("Slide " + (i + 1));
                d.setOnAction(e -> { show(k); if (!UI.calm()) timer.playFromStart(); });
                dots.getChildren().add(d);
            }

            // The text and dots sit at the bottom left, over the darker part of the photo.
            // Without photos the slide (with its preview card) sits in the middle instead.
            below.setMinHeight(0);
            VBox body = new VBox(above, holder, dots, below);
            body.setSpacing(28);
            body.setPadding(new Insets(84, 64, 56, 64));     // the top clears the title bar
            holder.setAlignment(Pos.BOTTOM_LEFT);
            getChildren().addAll(photos, scrim, body);
            var clip = new javafx.scene.shape.Rectangle();
            clip.widthProperty().bind(widthProperty());
            clip.heightProperty().bind(heightProperty());
            setClip(clip);

            timer.setOnFinished(e -> { show((index + 1) % slides.size()); timer.playFromStart(); });
            setOnMouseEntered(e -> timer.pause());
            setOnMouseExited(e -> { if (!UI.calm()) timer.play(); });
            sceneProperty().addListener((o, a, s) -> { if (s == null) timer.stop(); });   // stop after login
            show(0);
            if (!UI.calm()) timer.play();
        }

        void show(int i) {
            if (i == index) return;
            index = i;
            Slide s = slides.get(i);
            var url = LoginView.class.getResource("slides/" + s.photo());

            Label title = UI.label(s.title(), "slide-title"), text = UI.label(s.text(), "slide-text");
            title.setWrapText(true);
            text.setWrapText(true);
            VBox view = new VBox(12, UI.label("PHILADELPHIA MEDICAL CENTER", "slide-tag"), title, text);
            if (url == null) view.getChildren().add(0, new VBox(s.art(), spacer(28)));   // no photo: show the preview card
            view.setMaxWidth(560);
            pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("photo"), url != null);
            VBox.setVgrow(below, url == null ? Priority.ALWAYS : Priority.NEVER);
            VBox.setVgrow(above, Priority.ALWAYS);
            holder.setMinHeight(0);

            Region photo = url == null ? new Region() : new Photo(PHOTOS.computeIfAbsent(s.photo(), k -> new Image(url.toExternalForm())), s.focus());

            // A calm cross-fade: the new slide fades in over the old one
            fadeIn(photos, photo, 700);
            fadeIn(holder, view, 500);

            for (int k = 0; k < dots.getChildren().size(); k++) {
                Node d = dots.getChildren().get(k);
                d.getStyleClass().remove("active");
                if (k == i) d.getStyleClass().add("active");
            }
        }

        // A photo that fills its area like a cover, cropping the sides; focus picks which part stays in view
        static class Photo extends Region {
            ImageView view;
            double focus;

            Photo(Image image, double focus) {
                view = new ImageView(image);
                view.setSmooth(true);
                this.focus = focus;
                getChildren().add(view);
            }

            @Override
            protected void layoutChildren() {
                Image i = view.getImage();
                double scale = Math.max(getWidth() / i.getWidth(), getHeight() / i.getHeight());
                double w = i.getWidth() * scale, h = i.getHeight() * scale;
                view.setFitWidth(w);
                view.setFitHeight(h);
                view.relocate((getWidth() - w) * focus, (getHeight() - h) / 2);
            }
        }

        static Region spacer(double h) {
            Region r = new Region();
            r.setMinHeight(h);
            return r;
        }

        static void fadeIn(StackPane layer, Node next, int ms) {
            // Only the slide on top stays behind the new one; anything older is dropped straight away
            int n = layer.getChildren().size();
            if (n > 1) layer.getChildren().remove(0, n - 1);
            List<Node> old = List.copyOf(layer.getChildren());
            layer.getChildren().add(next);
            if (UI.calm() || old.isEmpty()) { layer.getChildren().removeAll(old); return; }
            next.setOpacity(0);
            FadeTransition in = new FadeTransition(Duration.millis(ms), next);
            in.setToValue(1);
            in.setOnFinished(e -> layer.getChildren().removeAll(old));
            in.play();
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
