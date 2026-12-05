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
    record Report(String name, String about, String icon, String input, String sql) { }

    List<Report> reports = List.of(
        new Report("Patients who visited on a date", "Everyone seen on one day", "visits", "date",
            "SELECT p.PatientID, p.Name AS Patient, d.Name AS Doctor, v.Ailment, v.CheckupVisitNumber "
            + "FROM PatientDetails v JOIN Patient p ON p.PatientID = v.PatientID JOIN Doctor d ON d.DoctorID = v.DoctorID "
            + "WHERE v.VisitDate = ? ORDER BY p.Name"),
        new Report("Patient history", "Every visit of one patient", "person", "patient",
            "SELECT v.VisitDate, d.Name AS Doctor, v.Ailment, v.Description, v.CheckupVisitNumber, v.ConsFees, v.OtherExpenses "
            + "FROM PatientDetails v JOIN Doctor d ON d.DoctorID = v.DoctorID WHERE v.PatientID = ? ORDER BY v.VisitDate DESC"),
        new Report("Hospital totals", "Doctors, patients, visits and money", "home", "",
            "SELECT (SELECT COUNT(*) FROM Doctor) AS Doctors, (SELECT COUNT(*) FROM Patient) AS Patients, "
            + "(SELECT COUNT(*) FROM PatientDetails) AS Visits, (SELECT COUNT(*) FROM Bill) AS Bills, "
            + "(SELECT COALESCE(SUM(BillAmount), 0) FROM Bill) AS TotalCollected"),
        new Report("Doctors by specialization", "How the team is spread", "doctor", "",
            "SELECT Specialization, COUNT(*) AS Doctors FROM Doctor GROUP BY Specialization ORDER BY Doctors DESC, Specialization"),
        new Report("Visits per doctor", "Workload between two dates", "reports", "range",
            "SELECT d.DoctorID, d.Name AS Doctor, d.Specialization, COUNT(v.PatientDetailsID) AS Visits, COALESCE(SUM(v.ConsFees), 0) AS Fees "
            + "FROM Doctor d LEFT JOIN PatientDetails v ON v.DoctorID = d.DoctorID AND v.VisitDate BETWEEN ? AND ? "
            + "GROUP BY d.DoctorID, d.Name, d.Specialization ORDER BY Visits DESC, d.Name"),
        new Report("Bills between dates", "Payments taken in a period", "billing", "range",
            "SELECT b.BillID, DATE_FORMAT(b.BillDate, '%Y-%m-%d %H:%i') AS BillDate, p.Name AS Patient, b.BillAmount, b.ModeOfPayment "
            + "FROM Bill b JOIN Patient p ON p.PatientID = b.PatientID WHERE DATE(b.BillDate) BETWEEN ? AND ? ORDER BY b.BillDate"),
        new Report("Patients with an unpaid balance", "Who still owes, largest first", "card", "",
            "SELECT p.PatientID, p.Name AS Patient, c.Charges, COALESCE(b.Paid, 0) AS Paid, c.Charges - COALESCE(b.Paid, 0) AS Balance "
            + "FROM Patient p JOIN (SELECT PatientID, SUM(ConsFees + OtherExpenses) AS Charges FROM PatientDetails GROUP BY PatientID) c "
            + "ON c.PatientID = p.PatientID LEFT JOIN (SELECT PatientID, SUM(BillAmount) AS Paid FROM Bill GROUP BY PatientID) b "
            + "ON b.PatientID = p.PatientID WHERE c.Charges - COALESCE(b.Paid, 0) > 0 ORDER BY Balance DESC"));

    ListView<String> menu = new ListView<>();
    DatePicker day = new DatePicker(LocalDate.now()), from = new DatePicker(LocalDate.now().withDayOfMonth(1)), to = new DatePicker(LocalDate.now());
    ComboBox<String> patient = new ComboBox<>();
    FlowPane inputs = new FlowPane(12, 12);
    TableView<String[]> table = UI.table();
    Label title = UI.label("", "card-title"), about = UI.label("", "muted"), summary = UI.label(" ", "count");
    StackPane icon = UI.badge("reports", 44);

    ReportsView() {
        HBox top = UI.header("Reports", "Ready-made questions about patients, doctors and money. Pick one on the left.");

        // Left: the list of reports, each with an icon and a line about it
        for (Report r : reports) menu.getItems().add(r.name());
        menu.getStyleClass().add("report-list");
        menu.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                if (empty || name == null) { setGraphic(null); setText(null); return; }
                Report r = reports.stream().filter(x -> x.name().equals(name)).findFirst().orElseThrow();
                Label n = UI.label(r.name(), "report-name"), a = UI.label(r.about(), "muted");
                n.setWrapText(true);
                HBox h = new HBox(12, UI.badge(r.icon(), 34), new VBox(2, n, a));
                h.setAlignment(Pos.CENTER_LEFT);
                setGraphic(h);
                setText(null);
            }
        });
        menu.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> choose());
        VBox listCard = UI.card(UI.label("REPORTS", "side-caption"), menu);
        VBox.setVgrow(menu, Priority.ALWAYS);

        for (DatePicker d : new DatePicker[]{day, from, to}) d.valueProperty().addListener((o, a, v) -> run());
        patient.valueProperty().addListener((o, a, v) -> run());
        patient.setPrefWidth(300);
        patient.setPromptText("Choose a patient");
        inputs.setAlignment(Pos.BOTTOM_LEFT);
        inputs.managedProperty().bind(inputs.visibleProperty());

        HBox head = new HBox(14, icon, new VBox(2, title, about), UI.grow(), summary);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox right = UI.card(head, inputs, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        BorderPane.setMargin(listCard, new Insets(0, 0, 24, 28));
        BorderPane.setMargin(right, new Insets(0, 28, 24, 16));

        // Responsive: a narrower report list on small windows
        widthProperty().addListener((o, a, w) -> listCard.setPrefWidth(w.doubleValue() < 900 ? 240 : 320));

        setTop(top);
        setLeft(listCard);
        setCenter(right);

        UI.load(() -> {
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
        about.setText(r.about());
        icon.getChildren().setAll(UI.icon(r.icon(), 22));
        inputs.getChildren().setAll(switch (r.input()) {
            case "date" -> List.<Node>of(UI.field("Date", day));
            case "range" -> List.<Node>of(UI.field("From", from), UI.field("To", to));
            case "patient" -> List.<Node>of(UI.field("Patient", patient));
            default -> List.<Node>of();
        });
        inputs.setVisible(!inputs.getChildren().isEmpty());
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
            UI.loading(table);
            UI.ready(table);
            summary.setText(r.input().equals("patient") ? "Pick a patient to see their history." : "Pick a date.");
            return;
        }
        if (r.input().equals("range") && from.getValue().isAfter(to.getValue())) {
            UI.loading(table);
            UI.ready(table);
            summary.setText("The From date must be on or before the To date.");
            return;
        }
        UI.loading(table);                       // skeleton rows while the report runs
        summary.setText("Running...");
        UI.load(() -> DB.query(r.sql(), args), res -> {
            if (current() != r) return;          // another report was picked meanwhile
            UI.show(table, res);
            int n = res.rows().size();
            summary.setText(n + (n == 1 ? " result" : " results"));
        }, e -> summary.setText("Could not run the report: " + e.getMessage()));
    }
}
