package application;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;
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

    ComboBox<String> patient = new ComboBox<>(), mode = new ComboBox<>();
    Label charges = UI.label("-"), paid = UI.label("-"), due = UI.label("-", "title"), message = new Label(" ");
    TextField amount = new TextField();
    Button generate = new Button("Generate bill");
    TableView<String[]> bills = UI.table();
    List<String[]> allBills = new ArrayList<>();
    FilteredList<String[]> shown;

    BillingView() {
        // Top: title and search
        TextField search = new TextField();
        search.setPromptText("Search bills");
        search.setPrefWidth(280);
        search.textProperty().addListener((o, a, text) -> filter(text));
        HBox top = new HBox(12, UI.label("Billing", "page-title"), UI.grow(), search);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("page-head");

        // Left: all bills. Double-click one (or use the button) to see and print the receipt.
        Button receipt = new Button("View / print receipt");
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
        VBox left = new VBox(10, bills, receipt);
        VBox.setVgrow(bills, Priority.ALWAYS);
        BorderPane.setMargin(left, new Insets(0, 16, 16, 24));

        // Right: new bill form
        patient.setMaxWidth(Double.MAX_VALUE);
        patient.valueProperty().addListener((o, a, v) -> showBalance());
        mode.getItems().addAll("Cash", "Card", "Cheque", "Online");
        mode.setValue("Cash");
        mode.setMaxWidth(Double.MAX_VALUE);
        generate.getStyleClass().add("primary");
        generate.setMaxWidth(Double.MAX_VALUE);
        generate.setOnAction(e -> generate());
        message.setWrapText(true);
        VBox totals = new VBox(6, line("Total charges", charges), line("Already paid", paid), new Separator(), line("Balance due", due));
        VBox form = new VBox(10, UI.label("New bill", "title"), UI.field("Patient", patient), totals,
                UI.field("Amount to pay ($)", amount), UI.field("Mode of payment", mode), generate, message);
        form.getStyleClass().add("form");
        ScrollPane side = new ScrollPane(form);
        side.setFitToWidth(true);
        side.setPrefWidth(380);
        side.setMinWidth(340);
        side.getStyleClass().add("form-scroll");

        setTop(top);
        setCenter(left);
        setRight(side);
        load();
        showBalance();
    }

    HBox line(String caption, Label value) {
        HBox h = new HBox(UI.label(caption, "muted"), UI.grow(), value);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    void load() {
        try {
            String keep = patient.getValue();
            List<String> items = new ArrayList<>();
            for (String[] r : DB.query("SELECT PatientID, Name FROM Patient ORDER BY Name").rows()) items.add(r[0] + " - " + r[1]);
            patient.getItems().setAll(items);
            patient.setValue(keep);

            DB.Result r = DB.query("SELECT b.BillID, DATE_FORMAT(b.BillDate, '%Y-%m-%d %H:%i') AS BillDate, b.PatientID, p.Name AS Patient, "
                    + "b.BillAmount, b.ModeOfPayment FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID ORDER BY b.BillID DESC");
            UI.columns(bills, r.columns());
            allBills = r.rows();
            filter("");
        } catch (SQLException e) {
            fail("Could not load bills: " + e.getMessage());
        }
    }

    void filter(String text) {
        String q = text.trim().toLowerCase();
        shown = new FilteredList<>(javafx.collections.FXCollections.observableArrayList(allBills),
                row -> q.isEmpty() || Arrays.stream(row).anyMatch(v -> v != null && v.toLowerCase().contains(q)));
        bills.setItems(shown);
    }

    String patientId() {
        return patient.getValue() == null ? null : patient.getValue().split(" - ")[0];
    }

    // What the patient owes: all visit charges minus everything already billed
    BigDecimal[] balance(String id) throws SQLException {
        BigDecimal c = new BigDecimal(DB.value("SELECT COALESCE(SUM(ConsFees + OtherExpenses), 0) FROM PatientDetails WHERE PatientID = ?", id));
        BigDecimal p = new BigDecimal(DB.value("SELECT COALESCE(SUM(BillAmount), 0) FROM Bill WHERE PatientID = ?", id));
        return new BigDecimal[]{c, p, c.subtract(p)};
    }

    void showBalance() {
        String id = patientId();
        if (id == null) {
            charges.setText("-"); paid.setText("-"); due.setText("-");
            amount.clear();
            generate.setDisable(true);
            return;
        }
        try {
            BigDecimal[] b = balance(id);
            charges.setText(UI.money(b[0]));
            paid.setText(UI.money(b[1]));
            due.setText(UI.money(b[2]));
            boolean owes = b[2].signum() > 0;
            amount.setText(owes ? b[2].setScale(2).toPlainString() : "");
            generate.setDisable(!owes);
            if (owes) message.setText(" ");
            else ok("Nothing to pay: this patient has no unpaid charges.");
        } catch (SQLException e) {
            fail("Could not work out the balance: " + e.getMessage());
        }
    }

    void generate() {
        String id = patientId();
        if (id == null) { fail("Pick a patient."); return; }
        BigDecimal pay;
        try { pay = new BigDecimal(amount.getText().trim()); }
        catch (NumberFormatException e) { fail("The amount must be a number, like 150 or 150.50."); return; }
        if (pay.signum() <= 0) { fail("The amount must be more than 0."); return; }
        if (pay.scale() > 2) { fail("The amount can have at most 2 decimal places."); return; }
        if (mode.getValue() == null) { fail("Pick a mode of payment."); return; }
        try {
            BigDecimal owed = balance(id)[2];      // checked again in case something changed
            if (pay.compareTo(owed) > 0) { fail("The amount can't be more than the balance due (" + UI.money(owed) + ")."); return; }
            if (!UI.confirm("Create a bill of " + UI.money(pay) + " for " + patient.getValue() + ", paid by " + mode.getValue().toLowerCase() + "?")) return;
            long billId = DB.insert("INSERT INTO Bill (PatientID, BillDate, BillAmount, ModeOfPayment) VALUES (?, NOW(), ?, ?)", id, pay, mode.getValue());
            load();
            showBalance();
            ok("Bill " + billId + " created.");
            receipt(String.valueOf(billId));
        } catch (SQLException e) {
            fail("Could not create the bill: " + e.getMessage());
        }
    }

    // Shows a receipt with a Print button
    void receipt(String billId) {
        try {
            DB.Result r = DB.query("SELECT b.BillID, DATE_FORMAT(b.BillDate, '%d %M %Y, %H:%i'), p.PatientID, p.Name, p.Address, "
                    + "b.BillAmount, b.ModeOfPayment FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID WHERE b.BillID = ?", Integer.parseInt(billId));
            if (r.rows().isEmpty()) { fail("Bill " + billId + " was not found."); return; }
            String[] b = r.rows().get(0);

            VBox paper = new VBox(8,
                UI.label("PHILADELPHIA MEDICAL CENTER", "title"),
                UI.label("Payment receipt", "muted"),
                new Separator(),
                line("Bill number", new Label(b[0])),
                line("Date", new Label(b[1])),
                line("Patient", new Label(b[3] + " (" + b[2] + ")")),
                line("Address", new Label(b[4])),
                line("Paid by", new Label(b[6])),
                new Separator(),
                line("Amount paid", UI.label(UI.money(b[5]), "tile-value")),
                UI.label("Printed by " + Main.staffName + " · MediConnect", "muted"));
            paper.getStyleClass().add("receipt");
            paper.setPrefWidth(420);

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
        } catch (SQLException e) {
            fail("Could not open the receipt: " + e.getMessage());
        }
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
        message.getStyleClass().setAll("label", "good");
    }

    void fail(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "bad");
    }
}
