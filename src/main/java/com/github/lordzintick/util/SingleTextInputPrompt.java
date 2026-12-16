package com.github.lordzintick.util;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.validation.ValidationGroup;
import net.mcreator.ui.validation.ValidationResult;
import net.mcreator.ui.validation.component.VTextField;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public class SingleTextInputPrompt {
    private SingleTextInputPrompt() {}

    public static Optional<String> show(MCreator parent, String title, String prompt, Validator... validators) {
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
}
