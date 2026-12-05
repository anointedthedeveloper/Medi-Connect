package application;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;
import javafx.collections.*;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.*;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Billing: pick a patient, see what they owe (all visit charges minus earlier bills),
// take a payment, and print the receipt. Every bill is listed on the left.
public class BillingView extends BorderPane {

    ComboBox<String> patient = new ComboBox<>();
    ToggleGroup mode = new ToggleGroup();
    Label charges = UI.label("-", "mock-strong"), paid = UI.label("-", "mock-strong"), due = UI.label("-", "due-amount"), message = new Label(" ");
    TextField amount = new TextField();
    Button generate = UI.button("Generate bill", "billing", "primary", "big-button");
    TableView<String[]> bills = UI.table();
    ObservableList<String[]> allBills = FXCollections.observableArrayList();
    FilteredList<String[]> shown = new FilteredList<>(allBills);
    FilterBar filters = new FilterBar(shown, FilterBar.dates("Date", "BillDate"), FilterBar.values("Payment", "ModeOfPayment"),
            FilterBar.ranges("Amount", "BillAmount", "0-99", "100-499", "500-"));
    BigDecimal owed = BigDecimal.ZERO;
    VBox left;
    ScrollPane side;

    BillingView() {
        // Top: title and search
        TextField search = UI.search("Search bills");
        search.textProperty().addListener((o, a, text) -> filters.setQuery(text));
        HBox top = UI.header("Billing", "Take payments against a patient's visits and print receipts.", UI.withIcon(search, "search"));

        // Left: all bills. Double-click one (or use the button) to see and print the receipt.
        bills.setItems(shown);
        Button receipt = UI.button("View / print receipt", "print");
        receipt.setOnAction(e -> {
            String[] row = bills.getSelectionModel().getSelectedItem();
            if (row == null) fail("Pick a bill from the list first.");
            else receipt(row[0]);
        });
        bills.setRowFactory(t -> {
            TableRow<String[]> row = new TableRow<>();
            row.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && !row.isEmpty()) receipt(row.getItem()[0]); });
            return row;
        });
        HBox listHead = new HBox(10, Dashboard.cardTitle("All bills", "Double-click a bill to open its receipt"), UI.grow(), receipt);
        listHead.setAlignment(Pos.CENTER_LEFT);
        left = UI.card(listHead, filters, bills);
        VBox.setVgrow(bills, Priority.ALWAYS);

        // Right: new bill form
        patient.setMaxWidth(Double.MAX_VALUE);
        patient.setPromptText("Choose a patient");
        patient.setVisibleRowCount(10);
        patient.valueProperty().addListener((o, a, v) -> showBalance());

        HBox modes = new HBox();                    // Cash | Card | Cheque | Online
        modes.getStyleClass().add("segmented");
        for (String m : List.of("Cash", "Card", "Cheque", "Online")) {
            ToggleButton t = new ToggleButton(m);
            t.setToggleGroup(mode);
            t.setUserData(m);
            t.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(t, Priority.ALWAYS);
            modes.getChildren().add(t);
        }
        mode.selectToggle(mode.getToggles().get(0));
        mode.selectedToggleProperty().addListener((o, a, t) -> { if (t == null) mode.selectToggle(a); });   // always one picked

        generate.setMaxWidth(Double.MAX_VALUE);
        generate.setOnAction(e -> generate());
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);

        VBox balance = new VBox(8, UI.label("BALANCE DUE", "side-caption"), due, new Separator(),
                line("Total charges", charges), line("Already paid", paid));
        balance.getStyleClass().add("balance");
        VBox form = new VBox(14, Dashboard.cardTitle("New bill", "Pick a patient to see what they owe."), UI.field("Patient", patient), balance,
                UI.field("Amount to pay (" + UI.symbol().trim() + ")", UI.withIcon(amount, "card")), UI.field("Mode of payment", modes), message, generate);
        form.getStyleClass().addAll("card", "form");
        side = new ScrollPane(form);
        side.setFitToWidth(true);
        side.getStyleClass().add("form-scroll");

        setTop(top);
        setCenter(left);
        setRight(side);

        // Responsive: the form moves under the list on narrow windows
        widthProperty().addListener((o, a, w) -> {
            boolean narrow = w.doubleValue() < 900;
            if (narrow && getRight() == side) { setRight(null); setBottom(side); }
            else if (!narrow && getBottom() == side) { setBottom(null); setRight(side); }
            BorderPane.setMargin(left, narrow ? new Insets(0, 20, 12, 20) : new Insets(0, 16, 24, 28));
            side.setPadding(narrow ? new Insets(0, 20, 20, 20) : new Insets(0, 28, 24, 0));
            side.setPrefWidth(narrow ? w.doubleValue() : Math.max(340, Math.min(440, w.doubleValue() * 0.32)));
            side.setPrefHeight(narrow ? Math.max(300, getHeight() * 0.5) : Region.USE_COMPUTED_SIZE);
        });

        showBalance();
        load(null);
    }

    String modeValue() {
        return mode.getSelectedToggle() == null ? null : (String) mode.getSelectedToggle().getUserData();
    }

    HBox line(String caption, Label value) {
        HBox h = new HBox(UI.label(caption, "muted"), UI.grow(), value);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    // Reloads the patient list and all bills, then runs after (if given)
    void load(Runnable after) {
        java.util.concurrent.Callable<Object[]> work = () -> {
            List<String> names = new ArrayList<>();
            for (String[] r : DB.query("SELECT PatientID, Name FROM Patient ORDER BY Name").rows()) names.add(r[0] + " - " + r[1]);
            DB.Result r = DB.query("SELECT b.BillID, DATE_FORMAT(b.BillDate, '%Y-%m-%d %H:%i') AS BillDate, b.PatientID, p.Name AS Patient, "
                    + "b.BillAmount, b.ModeOfPayment FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID ORDER BY b.BillID DESC");
            return new Object[]{names, r};
        };
        java.util.function.Consumer<Object[]> done = res -> {
            @SuppressWarnings("unchecked")
            List<String> names = (List<String>) res[0];
            DB.Result r = (DB.Result) res[1];
            if (!names.equals(patient.getItems())) {
                String keep = patient.getValue();
                patient.getItems().setAll(names);
                patient.setValue(keep);
            }
            if (bills.getColumns().isEmpty()) UI.columns(bills, r.columns());
            allBills.setAll(r.rows());
            filters.setColumns(r.columns());
            UI.fit(bills);
            if (after != null) after.run();
        };
        java.util.function.Consumer<Throwable> failed = e -> fail("Could not load bills: " + e.getMessage());
        if (bills.getColumns().isEmpty()) UI.load(work, done, failed);      // first time: skeleton rows
        else UI.async("Loading bills...", work, done, failed);
    }

    String patientId() {
        return patient.getValue() == null ? null : patient.getValue().split(" - ")[0];
    }

    // What the patient owes: all visit charges minus everything already billed
    static BigDecimal[] balance(String id) throws SQLException {
        BigDecimal c = new BigDecimal(DB.value("SELECT COALESCE(SUM(ConsFees + OtherExpenses), 0) FROM PatientDetails WHERE PatientID = ?", id));
        BigDecimal p = new BigDecimal(DB.value("SELECT COALESCE(SUM(BillAmount), 0) FROM Bill WHERE PatientID = ?", id));
        return new BigDecimal[]{c, p, c.subtract(p)};
    }

    void showBalance() {
        String id = patientId();
        if (id == null) {
            charges.setText("-");
            paid.setText("-");
            due.setText("-");
            amount.clear();
            owed = BigDecimal.ZERO;
            generate.setDisable(true);
            return;
        }
        UI.async("Working out the balance...", () -> balance(id), b -> {
            if (!id.equals(patientId())) return;    // a different patient was picked meanwhile
            charges.setText(UI.money(b[0]));
            paid.setText(UI.money(b[1]));
            due.setText(UI.money(b[2]));
            owed = b[2];
            boolean owes = owed.signum() > 0;
            amount.setText(owes ? owed.setScale(2).toPlainString() : "");
            generate.setDisable(!owes);
            if (owes) message.setVisible(false);
            else ok("Nothing to pay: this patient has no unpaid charges.");
        }, e -> fail("Could not work out the balance: " + e.getMessage()));
    }

    void generate() {
        String id = patientId();
        if (id == null) { fail("Pick a patient."); return; }
        BigDecimal pay;
        try { pay = new BigDecimal(amount.getText().trim()); }
        catch (NumberFormatException e) { fail("The amount must be a number, like 150 or 150.50."); return; }
        if (pay.signum() <= 0) { fail("The amount must be more than 0."); return; }
        if (pay.scale() > 2) { fail("The amount can have at most 2 decimal places."); return; }
        if (pay.compareTo(owed) > 0) { fail("The amount can't be more than the balance due (" + UI.money(owed) + ")."); return; }
        String how = modeValue();
        if (how == null) { fail("Pick a mode of payment."); return; }
        if (!UI.confirm("Create a bill of " + UI.money(pay) + " for " + patient.getValue() + ", paid by " + how.toLowerCase() + "?")) return;
        UI.async("Creating the bill...", () -> {
            if (pay.compareTo(balance(id)[2]) > 0)       // checked again in case something changed meanwhile
                throw new IllegalStateException("The balance changed. Please check the amount again.");
            return DB.insert("INSERT INTO Bill (PatientID, BillDate, BillAmount, ModeOfPayment) VALUES (?, NOW(), ?, ?)", id, pay, how);
        }, billId -> load(() -> {
            showBalance();
            ok("Bill " + billId + " created.");
            receipt(String.valueOf(billId));
        }), e -> fail(e instanceof IllegalStateException ? e.getMessage() : "Could not create the bill: " + e.getMessage()));
    }

    // Shows a receipt with a Print button
    void receipt(String billId) {
        UI.async("Opening the receipt...", () -> DB.query("SELECT b.BillID, DATE_FORMAT(b.BillDate, '%d %M %Y, %H:%i'), p.PatientID, p.Name, p.Address, "
                + "b.BillAmount, b.ModeOfPayment FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID WHERE b.BillID = ?", Integer.parseInt(billId)),
            r -> {
                if (r.rows().isEmpty()) { fail("Bill " + billId + " was not found."); return; }
                String[] b = r.rows().get(0);
                HBox band = new HBox(12, new javafx.scene.image.ImageView(UI.logo(36)),
                        new VBox(1, UI.label("MediConnect", "receipt-brand"), UI.label("Philadelphia Medical Center", "receipt-sub")),
                        UI.grow(), new VBox(1, UI.label("RECEIPT", "receipt-sub"), UI.label("No. " + b[0], "receipt-brand")));
                band.setAlignment(Pos.CENTER_LEFT);
                band.getStyleClass().add("receipt-band");
                HBox total = line("Amount paid", UI.label(UI.money(b[5]), "receipt-total"));
                total.getStyleClass().add("receipt-sum");
                VBox body = new VBox(10,
                    line("Date", new Label(b[1])),
                    line("Patient", new Label(b[3] + " (" + b[2] + ")")),
                    line("Address", new Label(b[4])),
                    line("Paid by", new Label(b[6])),
                    total,
                    UI.label("Received by " + Main.staffName + ". Thank you, and get well soon.", "muted"));
                body.setPadding(new Insets(20, 24, 22, 24));
                VBox paper = new VBox(band, body);
                paper.getStyleClass().add("receipt");
                paper.setPrefWidth(440);

                Dialog<ButtonType> d = new Dialog<>();
                d.setTitle("Receipt for bill " + b[0]);
                d.initOwner(Main.stage);
                UI.style(d);
                d.getDialogPane().setContent(paper);
                ButtonType print = new ButtonType("Print", ButtonBar.ButtonData.OK_DONE);
                d.getDialogPane().getButtonTypes().addAll(print, ButtonType.CLOSE);
                d.getDialogPane().lookupButton(print).addEventFilter(ActionEvent.ACTION, e -> {
                    e.consume();               // keep the receipt open while printing
                    print(paper);
                });
                d.showAndWait();
            }, e -> fail("Could not open the receipt: " + e.getMessage()));
    }

    void print(Node node) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            UI.error("No printer is set up on this computer.");
            return;
        }
        if (job.showPrintDialog(Main.stage) && job.printPage(node)) job.endJob();
        else job.cancelJob();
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
