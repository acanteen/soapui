/*
 * SoapUI, Copyright (C) 2004-2022 SmartBear Software
 *
 * Licensed under the EUPL, Version 1.1 or - as soon as they will be approved by the European Commission - subsequent 
 * versions of the EUPL (the "Licence"); 
 * You may not use this work except in compliance with the Licence. 
 * You may obtain a copy of the Licence at: 
 * 
 * http://ec.europa.eu/idabc/eupl 
 * 
 * Unless required by applicable law or agreed to in writing, software distributed under the Licence is 
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either 
 * express or implied. See the Licence for the specific language governing permissions and limitations 
 * under the Licence. 
 */

package com.eviware.soapui.support;

import com.eviware.soapui.support.swing.GradientPanel;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import com.eviware.soapui.support.ui.ModernTheme;

import java.awt.BorderLayout;
import java.awt.Font;

public class DescriptionPanel extends GradientPanel {
    private JLabel titleLabel;
    private JLabel descriptionLabel;

    public DescriptionPanel(String title, String description, ImageIcon icon) {
        super(new BorderLayout());
        // A flat header in the normal panel colour with a themed line underneath: the old white-to-grey gradient
        // left light text on a white background in dark mode.
        setOpaque(true);
        setBorder(BorderFactory.createCompoundBorder(ModernTheme.createSeparatorBorder(0, 0, 1, 0),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));

        descriptionLabel = new JLabel();
        setDescription(description);

        JPanel innerPanel = new JPanel(new BorderLayout());
        innerPanel.add(descriptionLabel, BorderLayout.CENTER);
        innerPanel.setOpaque(false);

        if (title != null) {
            descriptionLabel.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
            titleLabel = new JLabel() {
                @Override
                public void updateUI() {
                    super.updateUI();
                    setFont(getFont().deriveFont(Font.BOLD));
                }
            };
            setTitle(title);
            innerPanel.add(titleLabel, BorderLayout.NORTH);
        }
        add(innerPanel, BorderLayout.CENTER);

        if (icon != null) {
            JLabel iconLabel = new JLabel(icon);
            iconLabel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
            add(iconLabel, BorderLayout.EAST);
        }
    }

    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    public void setDescription(String description) {
        descriptionLabel.setText("<html>" + description + "</html>");
    }
}
