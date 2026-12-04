package application;

import java.util.function.Predicate;

// Add, view, update and delete doctors
public class DoctorView extends RecordView {

    DoctorView() {
        super("Doctors", "doctor", "Doctor", "D",
            "SELECT DoctorID, Name, Specialization, PhoneNo, EmailID FROM Doctor ORDER BY DoctorID",
            new Field("DoctorID", "Doctor ID", "id", 4),
            new Field("Name", "Full name", "name", 50),
            new Field("Specialization", "Specialization", "suggest", 50,
                "Cardiology", "Dermatology", "ENT", "General Practice", "Gynaecology", "Neurology",
                "Ophthalmology", "Orthopaedics", "Paediatrics", "Psychiatry", "Radiology", "Surgery"),
            new Field("PhoneNo", "Phone number", "phone", 15),
            new Field("EmailID", "E-mail", "email?", 30));
        addFilters(FilterBar.values("Specialization", "Specialization"),
            FilterBar.of("E-mail", "EmailID", "Has e-mail", (Predicate<String>) v -> !v.isBlank()));
    }
}
