package application;

import java.time.LocalDate;
import java.util.*;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

// Ready-made queries, e.g. patients who visited on a date, number of doctors, unpaid balances
public class ReportsView extends BorderPane {

    // input: what the report needs first. "" none, "date" one date, "range" two dates, "patient" a patient
    record Report(String name, String input, String sql) { }

    List<Report> reports = List.of(
        new Report("Patients who visited on a date", "date",
            "SELECT p.PatientID, p.Name AS Patient, d.Name AS Doctor, v.Ailment, v.CheckupVisitNumber "
            + "FROM PatientDetails v JOIN Patient p ON p.PatientID = v.PatientID JOIN Doctor d ON d.DoctorID = v.DoctorID "
            + "WHERE v.VisitDate = ? ORDER BY p.Name"),
        new Report("Patient history", "patient",
            "SELECT v.VisitDate, d.Name AS Doctor, v.Ailment, v.Description, v.CheckupVisitNumber, v.ConsFees, v.OtherExpenses "
            + "FROM PatientDetails v JOIN Doctor d ON d.DoctorID = v.DoctorID WHERE v.PatientID = ? ORDER BY v.VisitDate DESC"),
        new Report("Hospital totals", "",
            "SELECT (SELECT COUNT(*) FROM Doctor) AS Doctors, (SELECT COUNT(*) FROM Patient) AS Patients, "
            + "(SELECT COUNT(*) FROM PatientDetails) AS Visits, (SELECT COUNT(*) FROM Bill) AS Bills, "
            + "(SELECT COALESCE(SUM(BillAmount), 0) FROM Bill) AS TotalCollected"),
        new Report("Doctors by specialization", "",
            "SELECT Specialization, COUNT(*) AS Doctors FROM Doctor GROUP BY Specialization ORDER BY Doctors DESC, Specialization"),
        new Report("Visits per doctor", "range",
            "SELECT d.DoctorID, d.Name AS Doctor, d.Specialization, COUNT(v.PatientDetailsID) AS Visits, COALESCE(SUM(v.ConsFees), 0) AS Fees "
            + "FROM Doctor d LEFT JOIN PatientDetails v ON v.DoctorID = d.DoctorID AND v.VisitDate BETWEEN ? AND ? "
            + "GROUP BY d.DoctorID, d.Name, d.Specialization ORDER BY Visits DESC, d.Name"),
        new Report("Bills between dates", "range",
            "SELECT b.BillID, DATE_FORMAT(b.BillDate, '%Y-%m-%d %H:%i') AS BillDate, p.Name AS Patient, b.BillAmount, b.ModeOfPayment "
            + "FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID WHERE DATE(b.BillDate) BETWEEN ? AND ? ORDER BY b.BillDate"),
        new Report("Patients with an unpaid balance", "",
            "SELECT p.PatientID, p.Name AS Patient, c.Charges, COALESCE(b.Paid, 0) AS Paid, c.Charges - COALESCE(b.Paid, 0) AS Balance "
            + "FROM Patient p JOIN (SELECT PatientID, SUM(ConsFees + OtherExpenses) AS Charges FROM PatientDetails GROUP BY PatientID) c "
            + "ON c.PatientID = p.PatientID LEFT JOIN (SELECT PatientID, SUM(BillAmount) AS Paid FROM Bill GROUP BY PatientID) b "
            + "ON b.PatientID = p.PatientID WHERE c.Charges - COALESCE(b.Paid, 0) > 0 ORDER BY Balance DESC"));

    ListView<String> menu = new ListView<>();
    DatePicker day = new DatePicker(LocalDate.now()), from = new DatePicker(LocalDate.now().withDayOfMonth(1)), to = new DatePicker(LocalDate.now());
    ComboBox<String> patient = new ComboBox<>();
    FlowPane inputs = new FlowPane(10, 10);
    TableView<String[]> table = UI.table();
    Label title = UI.label("", "title"), summary = UI.label(" ", "muted");

    ReportsView() {
        HBox top = new HBox(UI.label("Reports", "page-title"));
        top.getStyleClass().add("page-head");

        for (Report r : reports) menu.getItems().add(r.name());
        menu.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> choose());
        BorderPane.setMargin(menu, new Insets(0, 0, 16, 24));

        for (DatePicker d : new DatePicker[]{day, from, to}) d.valueProperty().addListener((o, a, v) -> run());
        patient.valueProperty().addListener((o, a, v) -> run());
        patient.setPrefWidth(280);
        inputs.setAlignment(Pos.BOTTOM_LEFT);

        VBox right = new VBox(12, title, inputs, table, summary);
        VBox.setVgrow(table, Priority.ALWAYS);
        BorderPane.setMargin(right, new Insets(0, 24, 16, 16));

        // Responsive: a narrower report list on small windows
        widthProperty().addListener((o, a, w) -> menu.setPrefWidth(w.doubleValue() < 900 ? 200 : 270));

        setTop(top);
        setLeft(menu);
        setCenter(right);

        UI.async("Loading patients...", () -> {
            List<String> names = new ArrayList<>();
            for (String[] r : DB.query("SELECT PatientID, Name FROM Patient ORDER BY Name").rows()) names.add(r[0] + " - " + r[1]);
            return names;
        }, names -> patient.getItems().setAll(names), e -> summary.setText("Could not load patients: " + e.getMessage()));
        menu.getSelectionModel().select(0);
    }

    Report current() {
        return reports.get(Math.max(0, menu.getSelectionModel().getSelectedIndex()));
    }

    // A report was picked: show the inputs it needs, then run it
    void choose() {
        Report r = current();
        title.setText(r.name());
        inputs.getChildren().setAll(switch (r.input()) {
            case "date" -> List.<Node>of(UI.field("Date", day));
            case "range" -> List.<Node>of(UI.field("From", from), UI.field("To", to));
            case "patient" -> List.<Node>of(UI.field("Patient", patient));
            default -> List.<Node>of();
        });
        run();
    }

    void run() {
        Report r = current();
        Object[] args = switch (r.input()) {
            case "date" -> new Object[]{day.getValue()};
            case "range" -> new Object[]{from.getValue(), to.getValue()};
            case "patient" -> new Object[]{patient.getValue() == null ? null : patient.getValue().split(" - ")[0]};
            default -> new Object[0];
        };
        if (Arrays.asList(args).contains(null)) {
            table.getItems().clear();
            summary.setText(r.input().equals("patient") ? "Pick a patient to see their history." : "Pick a date.");
            return;
        }
        if (r.input().equals("range") && from.getValue().isAfter(to.getValue())) {
            table.getItems().clear();
            summary.setText("The From date must be on or before the To date.");
            return;
        }
        UI.async("Running the report...", () -> DB.query(r.sql(), args), res -> {
            if (current() != r) return;          // another report was picked meanwhile
            UI.show(table, res);
            int n = res.rows().size();
            summary.setText(n + (n == 1 ? " result" : " results"));
        }, e -> summary.setText("Could not run the report: " + e.getMessage()));
    }
}
