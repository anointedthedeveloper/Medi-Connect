package application;

import java.util.List;
import java.util.regex.*;
import javafx.animation.*;
import javafx.beans.property.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.transform.Transform;
import javafx.util.Duration;

// The app's animations, kept short and quiet: pages rise in, figures count up, messages pop,
// wrong input shakes, and grey "skeleton" shapes pulse while a page loads.
// Everything here is skipped when Settings > Appearance > Reduce motion is on.
public class Motion {

    static final Interpolator EASE_OUT = Interpolator.ofSpline(0.2, 0.8, 0.2, 1);

    // Fades a node in while it moves into place from (dx, dy): pages, cards, menu items
    static void enter(Node n, int delay, double dx, double dy) {
        if (UI.calm()) return;
        n.setOpacity(0);
        n.setTranslateX(dx);
        n.setTranslateY(dy);
        FadeTransition f = new FadeTransition(Duration.millis(260), n);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(340), n);
        t.setToX(0);
        t.setToY(0);
        t.setInterpolator(EASE_OUT);
        ParallelTransition p = new ParallelTransition(f, t);
        p.setDelay(Duration.millis(delay));
        p.play();
    }

    static void enter(Node n) { enter(n, 0, 0, 14); }

    // One after another, step ms apart
    static void stagger(List<? extends Node> nodes, int start, int step, double dx, double dy) {
        for (int i = 0; i < nodes.size(); i++) enter(nodes.get(i), start + i * step, dx, dy);
    }

    // Counts a figure up from zero to its final text, e.g. "24" or "$12,500.00"
    static void countUp(Label l, String text) {
        Matcher m = Pattern.compile("(\\D*)([\\d,]+(?:\\.(\\d+))?)(.*)").matcher(text == null ? "" : text);
        if (UI.calm() || !m.matches()) { l.setText(text); return; }
        String before = m.group(1), after = m.group(4);
        String format = "%" + (m.group(3) != null ? ",." + m.group(3).length() : ".0") + "f";
        DoubleProperty value = new SimpleDoubleProperty();
        value.addListener((o, a, v) -> l.setText(before + String.format(format, v.doubleValue()) + after));
        l.setText(before + String.format(format, 0.0) + after);
        Timeline t = new Timeline(new KeyFrame(Duration.millis(900),
                new KeyValue(value, Double.parseDouble(m.group(2).replace(",", "")), EASE_OUT)));
        t.setOnFinished(e -> l.setText(text));
        t.play();
    }

    // Grows a bar from empty to its value
    static void fill(ProgressBar b, double to, int delay) {
        if (UI.calm()) { b.setProgress(to); return; }
        b.setProgress(0);
        Timeline t = new Timeline(new KeyFrame(Duration.millis(800), new KeyValue(b.progressProperty(), to, EASE_OUT)));
        t.setDelay(Duration.millis(delay));
        t.play();
    }

    // A short side-to-side shake: a wrong password, a form that can't be saved
    static void shake(Node n) {
        if (UI.calm()) return;
        Timeline t = new Timeline();
        double[] x = {0, -9, 8, -6, 4, -2, 0};
        for (int i = 0; i < x.length; i++)
            t.getKeyFrames().add(new KeyFrame(Duration.millis(i * 55), new KeyValue(n.translateXProperty(), x[i])));
        t.play();
    }

    // A message appears: a quick fade and a slight grow
    static void pop(Node n) {
        if (UI.calm()) return;
        n.setOpacity(0);
        n.setScaleX(0.97);
        n.setScaleY(0.97);
        FadeTransition f = new FadeTransition(Duration.millis(180), n);
        f.setToValue(1);
        ScaleTransition s = new ScaleTransition(Duration.millis(220), n);
        s.setToX(1);
        s.setToY(1);
        s.setInterpolator(EASE_OUT);
        new ParallelTransition(f, s).play();
    }

    // Light / dark switch: a picture of the old look fades away over the new one
    static void crossfade(StackPane host) {
        if (UI.calm() || host.getScene() == null || host.getWidth() <= 0) return;
        double scale = host.getScene().getWindow().getOutputScaleX();
        SnapshotParameters p = new SnapshotParameters();
        p.setTransform(Transform.scale(scale, scale));
        ImageView old = new ImageView(host.snapshot(p, null));
        old.setFitWidth(host.getWidth());
        old.setFitHeight(host.getHeight());
        old.setMouseTransparent(true);
        old.setManaged(false);
        host.getChildren().add(old);
        FadeTransition f = new FadeTransition(Duration.millis(320), old);
        f.setToValue(0);
        f.setOnFinished(e -> host.getChildren().remove(old));
        f.play();
    }

    // ----- Skeletons: the page's shape in grey while its data loads -----

    static Region bone(double w, double h) {
        Region r = new Region();
        r.getStyleClass().add("skeleton");
        r.setPrefSize(w, h);
        r.setMinSize(Math.min(w, 24), h);
        r.setMaxSize(w, h);
        return r;
    }

    // Rows of grey bars, the shape of a table that is still loading
    static VBox tableBones(int rows) {
        double[] widths = {70, 150, 120, 90, 110};
        VBox v = new VBox(14);
        v.setPadding(new javafx.geometry.Insets(18, 16, 18, 16));
        v.getStyleClass().add("skeleton-table");
        for (int r = 0; r < rows; r++) {
            HBox row = new HBox(22);
            for (int c = 0; c < widths.length; c++) row.getChildren().add(bone(widths[c] * (0.7 + ((r * 7 + c * 3) % 5) / 10.0), 12));
            v.getChildren().add(row);
        }
        pulse(v);
        return v;
    }

    // A soft, endless pulse that only runs while the node is on screen
    static void pulse(Node n) {
        if (UI.calm()) return;
        FadeTransition f = new FadeTransition(Duration.millis(850), n);
        f.setFromValue(1);
        f.setToValue(0.45);
        f.setAutoReverse(true);
        f.setCycleCount(Animation.INDEFINITE);
        n.sceneProperty().addListener((o, a, s) -> { if (s == null) f.stop(); else f.play(); });
        if (n.getScene() != null) f.play();
    }
}
