package application;

import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Staff accounts (administrator only): create a sign-in for a new staff member with a role,
// change someone's role, reset a forgotten password, or remove an account.
// The role decides which pages they see (Dashboard.ACCESS). Passwords are saved as SHA-256 hashes.
public class StaffView extends BorderPane {

    TableView<String[]> list = UI.table();
    javafx.collections.ObservableList<String[]> all = javafx.collections.FXCollections.observableArrayList();
    javafx.collections.transformation.FilteredList<String[]> shown = new javafx.collections.transformation.FilteredList<>(all);
    FilterBar filters = new FilterBar(shown, FilterBar.values("Role", "Role"));
    TextField id = new TextField(), name = new TextField();
    PasswordField password = new PasswordField(), again = new PasswordField();
    ComboBox<String> role = new ComboBox<>();
    Label access = UI.label("", "muted");
    Label formTitle = UI.label("New staff account", "card-title"), formHint = UI.label("", "muted"),
          count = UI.label("", "count"), message = new Label(" ");
    Button create = UI.button("Create account", "staff", "primary"), reset = UI.button("Save changes", "check", "primary"),
           delete = UI.button("Delete", "delete", "danger"), clear = UI.button("Clear", null);

    StaffView() {
        TextField search = UI.search("Search staff");
        search.textProperty().addListener((o, a, text) -> filters.setQuery(text));
        filters.changed = () -> count.setText(shown.size() == all.size() ? String.valueOf(all.size()) : shown.size() + " of " + all.size());
        list.setItems(shown);
        HBox top = UI.header("Staff", "Create sign-in accounts for the people who use MediConnect.", UI.withIcon(search, "search"));

        // Left: every account. Click one to reset its password or delete it.
        list.getSelectionModel().selectedItemProperty().addListener((o, a, row) -> { if (row != null) pick(row); });
        HBox listHead = new HBox(10, UI.label("All staff", "card-title"), count);
        listHead.setAlignment(Pos.CENTER_LEFT);
        VBox listCard = UI.card(listHead, filters, list);
        VBox.setVgrow(list, Priority.ALWAYS);

        // Right: the form
        id.setEditable(false);
        id.setFocusTraversable(false);
        id.setPromptText("Set automatically");
        id.getStyleClass().add("locked");
        role.getItems().setAll(Dashboard.ROLES);
        role.setMaxWidth(Double.MAX_VALUE);
        role.valueProperty().addListener((o, a, r) -> access.setText(r == null ? ""
                : "Can open: Home, " + String.join(", ", Dashboard.ACCESS.get(r)) + ", Settings"));
        access.setWrapText(true);
        formHint.setWrapText(true);
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);
        create.setOnAction(e -> create());
        reset.setOnAction(e -> reset());
        delete.setOnAction(e -> delete());
        clear.setOnAction(e -> { clearForm(); message.setVisible(false); });
        HBox buttons = new HBox(8, create, reset, delete, clear);
        for (Button b : new Button[]{create, reset, delete, clear}) {
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.managedProperty().bind(b.visibleProperty());
        }
        VBox form = UI.card(new VBox(2, formTitle, formHint), UI.field("Staff ID", id), UI.field("Full name", name),
                new VBox(5, UI.label("Role", "caption"), role, access),
                UI.field("Password", password), UI.field("Type the password again", again), message, buttons);
        form.getStyleClass().add("form");
        form.setMaxHeight(Region.USE_PREF_SIZE);
        ScrollPane side = new ScrollPane(form);     // scrolls on short windows
        side.setFitToWidth(true);
        side.getStyleClass().add("form-scroll");

        setTop(top);
        setCenter(listCard);
        setRight(side);
        widthProperty().addListener((o, a, w) -> {
            boolean narrow = w.doubleValue() < 900;
            if (narrow && getRight() == side) { setRight(null); setBottom(side); }
            else if (!narrow && getBottom() == side) { setBottom(null); setRight(side); }
            BorderPane.setMargin(listCard, narrow ? new Insets(0, 20, 12, 20) : new Insets(0, 16, 24, 28));
            side.setPadding(narrow ? new Insets(0, 20, 20, 20) : new Insets(0, 28, 24, 0));
            side.setPrefWidth(narrow ? w.doubleValue() : Math.max(340, Math.min(440, w.doubleValue() * 0.32)));
        });

        clearForm();
        load(null);
    }

    void load(Runnable after) {
        java.util.concurrent.Callable<DB.Result> work = () -> DB.query("SELECT StaffID, StaffName AS Name, Role FROM Staff ORDER BY StaffID");
        java.util.function.Consumer<DB.Result> done = r -> {
            if (list.getColumns().isEmpty()) UI.columns(list, r.columns());
            all.setAll(r.rows());
            filters.setColumns(r.columns());
            UI.fit(list);
            if (after != null) after.run();
        };
        java.util.function.Consumer<Throwable> failed = e -> fail("Could not load staff: " + e.getMessage());
        if (list.getColumns().isEmpty()) UI.load(work, done, failed);       // first time: skeleton rows
        else UI.async("Loading staff...", work, done, failed);
    }

    // A row was clicked: reset password / delete mode
    void pick(String[] row) {
        id.setText(row[0]);
        name.setText(row[1]);
        name.setEditable(false);
        role.setValue(row.length > 2 ? row[2] : null);
        role.setDisable(row[0].equals("S001"));          // the main administrator always stays one
        password.clear();
        again.clear();
        formTitle.setText("Staff account " + row[0]);
        formHint.setText("Change the role, type a new password to reset it, or delete the account.");
        mode(true);
        message.setVisible(false);
    }

    void clearForm() {
        list.getSelectionModel().clearSelection();
        id.clear();
        name.clear();
        name.setEditable(true);
        role.setDisable(false);
        role.setValue("Receptionist");
        password.clear();
        again.clear();
        formTitle.setText("New staff account");
        formHint.setText("The new staff member signs in with the ID shown after you create the account.");
        mode(false);
    }

    void mode(boolean existing) {
        create.setVisible(!existing);
        reset.setVisible(existing);
        delete.setVisible(existing);
    }

    // Checks the two password boxes. Returns the problem, or null if the password is fine.
    String checkPassword() {
        String problem = Dashboard.weak(password.getText());
        if (problem == null && !password.getText().equals(again.getText())) problem = "The two passwords don't match.";
        return problem;
    }

    void create() {
        String n = name.getText().trim();
        String r = role.getValue();
        String problem = n.isEmpty() ? "Full name is required."
                : !n.matches("[\\p{L} .'-]+") ? "Full name can only have letters, spaces, dots, hyphens and apostrophes."
                : n.length() > 50 ? "Full name can be at most 50 characters."
                : r == null ? "Pick a role."
                : checkPassword();
        if (problem != null) { fail(problem); return; }
        String pw = password.getText();
        UI.async("Creating the account...", () -> {
            String newId = DB.nextId("Staff", "StaffID", "S");
            DB.update("INSERT INTO Staff (StaffID, StaffName, Password, Role) VALUES (?, ?, ?, ?)", newId, n, DB.hash(newId, pw), r);
            return newId;
        }, newId -> load(() -> {
            clearForm();
            ok("Account created. " + n + " (" + r.toLowerCase() + ") signs in with staff ID " + newId + ".");
        }), e -> fail("Could not create the account: " + e.getMessage()));
    }

    // Saves the role, and the new password if one was typed
    void reset() {
        String who = id.getText(), r = role.getValue();
        boolean newPassword = !password.getText().isEmpty() || !again.getText().isEmpty();
        String problem = r == null ? "Pick a role." : newPassword ? checkPassword() : null;
        if (problem != null) { fail(problem); return; }
        String pw = password.getText();
        UI.async("Saving the account...", () -> {
            DB.update("UPDATE Staff SET Role = ? WHERE StaffID = ?", who.equals("S001") ? "Administrator" : r, who);
            if (newPassword) DB.update("UPDATE Staff SET Password = ? WHERE StaffID = ?", DB.hash(who, pw), who);
            return newPassword;
        }, changedPassword -> load(() -> {
            password.clear();
            again.clear();
            ok("Saved " + who + (changedPassword ? ": role and new password." : ": role is " + r.toLowerCase() + "."));
        }), e -> fail("Could not save: " + e.getMessage()));
    }

    void delete() {
        String who = id.getText();
        if (who.equals("S001")) { fail("The administrator account (S001) can't be deleted."); return; }
        if (who.equals(Main.staffId)) { fail("You can't delete the account you are signed in with."); return; }
        if (!UI.confirm("Delete the account " + who + " (" + name.getText() + ")? They will no longer be able to sign in.")) return;
        UI.async("Deleting the account...", () -> DB.update("DELETE FROM Staff WHERE StaffID = ?", who),
            n -> load(() -> { clearForm(); ok("Account " + who + " was deleted."); }),
            e -> fail("Could not delete the account: " + e.getMessage()));
    }

    void ok(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-good");
        message.setVisible(true);
    }

    void fail(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "alert-bad");
        message.setVisible(true);
    }
}
