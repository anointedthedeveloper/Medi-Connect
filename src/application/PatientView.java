package application;

import java.util.function.Predicate;

// Add, view, update and delete patients
public class PatientView extends RecordView {

    PatientView() {
        super("Patients", "patient", "Patient", "P",
            "SELECT PatientID, Name, Address, Gender, Age, BloodGroup, Weight, Height FROM Patient ORDER BY PatientID",
            new Field("PatientID", "Patient ID", "id", 4),
            new Field("Name", "Full name", "name", 50),
            new Field("Address", "Address", "text", 40),
            new Field("Gender", "Gender", "choice", 1, "M", "F"),
            new Field("Age", "Age", "int", 130),
            new Field("BloodGroup", "Blood group", "choice?", 4, "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"),
            new Field("Weight", "Weight (kg)", "decimal?", 500),
            new Field("Height", "Height (cm)", "decimal?", 300));
        addFilters(FilterBar.of("Gender", "Gender", "Male", (Predicate<String>) "M"::equals, "Female", (Predicate<String>) "F"::equals),
            FilterBar.ranges("Age", "Age", "0-17", "18-39", "40-64", "65-"),
            FilterBar.values("Blood group", "BloodGroup"));
    }
}
