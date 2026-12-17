package com.github.lordzintick.util;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.validation.ValidationGroup;
import net.mcreator.ui.validation.ValidationResult;
import net.mcreator.ui.validation.component.VComboBox;
import net.mcreator.ui.validation.component.VTextField;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public class DialogUtil {
    public static Optional<String> textField(MCreator parent, String title, String prompt, List<Validator> validators) {
        JDialog dialog = new JDialog(parent, title, true);
        ValidationGroup group = new ValidationGroup();
        AtomicReference<String> result = new AtomicReference<>();

        VTextField field = new VTextField(20);
        field.enableRealtimeValidation();
        field.setValidator(() -> {
            String text = field.getText().trim();

            if (validators != null) {
                for (Validator validator : validators) {
                    ValidationResult result1 = validator.validate(text);
                    if (result1.type() == ValidationResult.Type.ERROR || result1.type() == ValidationResult.Type.WARNING) {
                        return result1;
                    }
                }
            }

            return ValidationResult.PASSED;
        });
        group.addValidationElement(field);

        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");

        okButton.addActionListener(e -> {
            if (group.validateIsErrorFree()) {
                result.set(field.getText().trim());
                dialog.dispose();
            }
        });
        cancelButton.addActionListener(e -> dialog.dispose());

        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(new JLabel(prompt), BorderLayout.NORTH);
        content.add(field, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(cancelButton);
        buttons.add(okButton);

        dialog.setLayout(new BorderLayout());
        dialog.add(content, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(okButton);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return Optional.ofNullable(result.get());
    }

    public static Optional<Pair<String, String>> textFieldPlusDropdown(MCreator parent, String title, String prompt, List<String> options, List<Validator> textValidators, List<Validator> dropdownValidators) {
        JDialog dialog = new JDialog(parent, title, true);
        ValidationGroup group = new ValidationGroup();
        AtomicReference<Pair<String, String>> result = new AtomicReference<>();

        VTextField field = new VTextField(20);
        field.enableRealtimeValidation();
        field.setValidator(() -> {
            String text = field.getText().trim();

            for (Validator validator : textValidators) {
                ValidationResult result1 = validator.validate(text);
                if (result1.type() == ValidationResult.Type.ERROR || result1.type() == ValidationResult.Type.WARNING) {
                    return result1;
                }
            }

            return ValidationResult.PASSED;
        });
        group.addValidationElement(field);

        VComboBox<String> dropdown = new VComboBox<>(options.toArray(String[]::new));
        dropdown.enableRealtimeValidation();
        dropdown.setValidator(() -> {
            String text = field.getText().trim();

            for (Validator validator : dropdownValidators) {
                ValidationResult result1 = validator.validate(text);
                if (result1.type() == ValidationResult.Type.ERROR || result1.type() == ValidationResult.Type.WARNING) {
                    return result1;
                }
            }

            return ValidationResult.PASSED;
        });

        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");

        okButton.addActionListener(e -> {
            if (group.validateIsErrorFree()) {
                result.set(new ImmutablePair<>(field.getText().trim(), dropdown.getSelectedItem()));
                dialog.dispose();
            }
        });
        cancelButton.addActionListener(e -> dialog.dispose());

        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(new JLabel(prompt), BorderLayout.NORTH);
        content.add(dropdown, BorderLayout.SOUTH);
        content.add(field, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(cancelButton);
        buttons.add(okButton);

        dialog.setLayout(new BorderLayout());
        dialog.add(content, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(okButton);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return Optional.ofNullable(result.get());
    }
}
