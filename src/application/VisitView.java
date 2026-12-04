package application;

import java.sql.SQLException;
import java.util.Map;
import java.util.function.Predicate;

// Patient visits (the PatientDetails table): which doctor saw which patient, the diagnosis and the charges
public class VisitView extends RecordView {

    VisitView() {
        super("Visits", "visit", "PatientDetails", "V",
            "SELECT v.PatientDetailsID, v.VisitDate, v.PatientID, p.Name AS Patient, v.DoctorID, d.Name AS Doctor, "
                + "v.Ailment, v.Description, v.CheckupVisitNumber, v.ConsFees, v.OtherExpenses "
                + "FROM PatientDetails v JOIN Patient p ON p.PatientID = v.PatientID JOIN Doctor d ON d.DoctorID = v.DoctorID "
                + "ORDER BY v.VisitDate DESC, v.PatientDetailsID DESC",
            new Field("PatientDetailsID", "Visit ID", "id", 4),
            new Field("VisitDate", "Visit date", "date", 10),
            new Field("PatientID", "Patient", "lookup", 4, "SELECT PatientID, Name FROM Patient ORDER BY Name"),
            new Field("DoctorID", "Doctor", "lookup", 4, "SELECT DoctorID, CONCAT(Name, ' (', Specialization, ')') FROM Doctor ORDER BY Name"),
            new Field("Ailment", "Ailment", "text", 50),
            new Field("Description", "Diagnosis and treatment", "area?", 150),
            new Field("CheckupVisitNumber", "Visit number", "auto", 0),
            new Field("ConsFees", "Consultation fee (" + UI.symbol().trim() + ")", "int", 100000),
            new Field("OtherExpenses", "Other expenses, e.g. X-ray (" + UI.symbol().trim() + ")", "int?", 1000000));
        addFilters(FilterBar.dates("Date", "VisitDate"),
            FilterBar.values("Doctor", "Doctor"),
            FilterBar.of("Type", "CheckupVisitNumber",
                "First visits", (Predicate<String>) "1"::equals,
                "Follow-ups", (Predicate<String>) v -> !"1".equals(v)));
    }

    // New visit: number it after the patient's earlier visits (1st, 2nd ...) so follow-ups can be tracked
    @Override
    void beforeSave(Map<String, Object> values, boolean isNew) throws SQLException {
        if (values.get("OtherExpenses") == null) values.put("OtherExpenses", 0);
        if (isNew || values.get("CheckupVisitNumber") == null)
            values.put("CheckupVisitNumber", Integer.parseInt(
                DB.value("SELECT COUNT(*) + 1 FROM PatientDetails WHERE PatientID = ?", values.get("PatientID"))));
    }
}
