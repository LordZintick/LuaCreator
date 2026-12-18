package com.github.lordzintick.util;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.JMinMaxSpinner;
import net.mcreator.ui.validation.ValidationGroup;
import net.mcreator.ui.validation.ValidationResult;
import net.mcreator.ui.validation.component.VComboBox;
import net.mcreator.ui.validation.component.VTextField;
import net.mcreator.ui.views.editor.image.tool.component.JSlidingSpinner;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.luaj.vm2.LuaValue;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

public class DialogUtil {
    public record InputComponent<T extends JComponent, R>(T uiComp, Optional<Function<T, R>> getter) {
        public InputComponent(T uiComp) {
            this(uiComp, Optional.empty());
        }

        public InputComponent(T uiComp, Function<T, R> getter) {
            this(uiComp, Optional.of(getter));
        }

        public R get() {return getter.orElse(_ -> null).apply(uiComp);}
    }

    public static <T> LuaValue showDialog(Supplier<Optional<T>> dialoger, Function<T, LuaValue> mapper) {
        Optional<T> value = dialoger.get();
        return value.isEmpty() ? LuaValue.NIL : mapper.apply(value.get());
    }

    public static List<Object> openGenericInputDialog(MCreator parent, String title, InputComponent<?, ?>... components) {
        JDialog dialog = new JDialog(parent, title, true);
        List<Object> result = new ArrayList<>();

        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");

        okButton.addActionListener(_ -> {
            for (InputComponent<?, ?> component : components) {
                Object value = component.get();
                if (value == null) continue;

                result.add(value);
            }
            dialog.dispose();
        });
        cancelButton.addActionListener(_ -> dialog.dispose());

        JPanel content = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        for (InputComponent<?, ?> component : components) {
            if (component.uiComp instanceof JSeparator) {
                gbc.gridwidth = GridBagConstraints.REMAINDER;
            }
            content.add(component.uiComp, gbc);
            gbc.gridwidth = 1;
        }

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

        return Collections.unmodifiableList(result);
    }

    public static Optional<String> textField(MCreator parent, String title, String prompt, List<Validator> validators) {
        ValidationGroup group = new ValidationGroup();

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

        return openGenericInputDialog(parent, title, new InputComponent<>(new JLabel(prompt)), new InputComponent<>(field, VTextField::getText))
                .stream().filter(obj -> obj instanceof String).map(String::valueOf).findFirst();
    }

    public static Optional<Double> numberField(MCreator parent, String title, String prompt, double value, double min, double max, double stepSize) {
        return openGenericInputDialog(parent, title, new InputComponent<>(new JLabel(prompt)),
                new InputComponent<>(new JSpinner(new SpinnerNumberModel(value, min, max, stepSize)), JSpinner::getValue))
                .stream().filter(o -> o instanceof Number).map(o -> ((Number) o).doubleValue()).findFirst();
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
