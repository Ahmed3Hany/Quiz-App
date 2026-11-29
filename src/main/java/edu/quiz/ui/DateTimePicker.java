package edu.quiz.ui;

import javax.swing.*;
import javax.swing.event.ChangeListener;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;

/** Compact date and time spinner controls for exam scheduling. */
public final class DateTimePicker extends JPanel {
    private final JSpinner date;
    private final JSpinner time;

    public DateTimePicker(LocalDateTime initial) {
        super(new FlowLayout(FlowLayout.LEFT, 4, 0));
        setOpaque(false);
        Date now=Date.from(initial.atZone(ZoneId.systemDefault()).toInstant());
        date=new JSpinner(new SpinnerDateModel(now,null,null,Calendar.DAY_OF_MONTH));
        time=new JSpinner(new SpinnerDateModel(now,null,null,Calendar.MINUTE));
        date.setEditor(new JSpinner.DateEditor(date,"yyyy-MM-dd"));
        time.setEditor(new JSpinner.DateEditor(time,"HH:mm"));
        date.setToolTipText("Choose date (yyyy-MM-dd)");
        time.setToolTipText("Choose time (HH:mm)");
        date.setPreferredSize(new java.awt.Dimension(132,Theme.CONTROL_HEIGHT));
        time.setPreferredSize(new java.awt.Dimension(90,Theme.CONTROL_HEIGHT));
        add(date);add(Theme.label("at",13,false,Theme.MUTED));add(time);
    }

    public LocalDateTime getDateTime() {
        LocalDate day=((Date)date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalTime clock=((Date)time.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
        return LocalDateTime.of(day,clock);
    }

    public void setDateTime(LocalDateTime value) {
        Date d=Date.from(value.atZone(ZoneId.systemDefault()).toInstant());
        date.setValue(d);time.setValue(d);
    }

    public void addChangeListener(ChangeListener listener) {
        date.addChangeListener(listener);time.addChangeListener(listener);
    }
}
