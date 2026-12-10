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

package com.eviware.soapui.support.editor.views;

import com.eviware.soapui.support.editor.EditorDocument;
import com.eviware.soapui.support.editor.EditorLocation;
import com.eviware.soapui.support.editor.EditorLocationListener;
import com.eviware.soapui.support.editor.xml.XmlDocument;
import com.eviware.soapui.support.editor.xml.XmlEditor;
import com.eviware.soapui.support.editor.xml.XmlEditorView;

import javax.swing.SwingUtilities;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.HashSet;
import java.util.Set;

/**
 * Abstract base-class to be extended by XmlViews
 *
 * @author ole.matzura
 */

public abstract class AbstractXmlEditorView<T extends XmlDocument> implements XmlEditorView<T>, PropertyChangeListener {
    private String title;
    private volatile boolean isActive;
    private PropertyChangeSupport propertyChangeSupport = new PropertyChangeSupport(this);
    private T xmlDocument;
    private boolean editorDocumentChanged;
    private volatile boolean edtUpdatePending;
    private Set<EditorLocationListener<T>> listeners = new HashSet<>();
    private XmlEditor<T> editor;
    private final String viewId;

    public AbstractXmlEditorView(String title, XmlEditor<T> xmlEditor, String viewId) {
        super();
        this.title = title;
        editor = xmlEditor;
        this.viewId = viewId;
        editorDocumentChanged = false;
    }

    protected PropertyChangeSupport getPropertyChangeSupport() {
        return propertyChangeSupport;
    }

    public String getViewId() {
        return viewId;
    }

    public boolean activate(EditorLocation<T> location) {
        isActive = true;
        update();

        return true;
    }

    public void update() {
        if (editorDocumentChanged) {
            documentUpdated();
            editorDocumentChanged = false;
        }
    }

    public boolean deactivate() {
        isActive = false;
        editorDocumentChanged = false;

        return true;
    }

    public boolean isActive() {
        return isActive;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        String oldTitle = this.title;
        this.title = title;

        propertyChangeSupport.firePropertyChange(TITLE_PROPERTY, oldTitle, title);
    }

    public void addPropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        propertyChangeSupport.addPropertyChangeListener(propertyName, listener);
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        propertyChangeSupport.addPropertyChangeListener(listener);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        propertyChangeSupport.removePropertyChangeListener(listener);
    }

    public void removePropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        propertyChangeSupport.removePropertyChangeListener(propertyName, listener);
    }

    public T getDocument() {
        return xmlDocument;
    }

    public void setDocument(T xmlDocument) {
        if (this.xmlDocument != null) {
            this.xmlDocument.removePropertyChangeListener(EditorDocument.DOCUMENT_PROPERTY, this);
        }

        this.xmlDocument = xmlDocument;
        editorDocumentChanged = false;

        if (xmlDocument != null) {
            this.xmlDocument.addPropertyChangeListener(EditorDocument.DOCUMENT_PROPERTY, this);
            if (isActive()) {
                documentUpdated();
            } else {
                editorDocumentChanged = true;
            }
        } else {
            if (isActive()) {
                documentUpdated();
            } else {
                editorDocumentChanged = true;
            }
        }
    }

    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getSource() == this.xmlDocument && evt.getPropertyName().equals(EditorDocument.DOCUMENT_PROPERTY)) {
            if (!SwingUtilities.isEventDispatchThread()) {
                // Documents change on submit and test-runner threads, but documentUpdated() updates Swing
                // components, so hop to the EDT. Changes that arrive before the update runs are coalesced:
                // documentUpdated() always reads the latest content.
                // If this view is showing, prepare the content on this thread first: for responses this does the
                // (cached) pretty-printing, which would otherwise run on the EDT. Hidden views are updated when
                // they are shown, so preparing content for them would only waste time (for a JSON response the
                // XML form is a full JSON-to-XML conversion).
                if (isActive()) {
                    try {
                        prepareDocumentContent();
                    } catch (RuntimeException e) {
                        // The EDT update reads the content again and handles the problem there
                    }
                }
                if (!edtUpdatePending) {
                    edtUpdatePending = true;
                    SwingUtilities.invokeLater(new Runnable() {
                        public void run() {
                            edtUpdatePending = false;
                            onDocumentChanged();
                        }
                    });
                }
                return;
            }
            onDocumentChanged();
        }
    }

    /**
     * Called on the thread that changed the document, before the view is updated on the EDT, so that expensive
     * content preparation (formatting, conversion) happens off the EDT. Only called while the view is active.
     */
    protected void prepareDocumentContent() {
        xmlDocument.getDocumentContent(EditorDocument.Format.XML).getContentAsString();
    }

    private void onDocumentChanged() {
        if (isActive()) {
            documentUpdated();
        } else {
            editorDocumentChanged = true;
        }
    }

    /**
     * Called when document content is updated. If not active at the moment the call will come once the editor becomes active.
     */
    public void documentUpdated(){
    }

    public void release() {
        if (this.xmlDocument != null) {
            this.xmlDocument.removePropertyChangeListener(EditorDocument.DOCUMENT_PROPERTY, this);
            this.xmlDocument = null;
        }
    }

    public void addLocationListener(EditorLocationListener<T> listener) {
        listeners.add(listener);
    }

    public void removeLocationListener(EditorLocationListener<T> listener) {
        listeners.remove(listener);
    }

    public void fireLocationChanged(EditorLocation<T> location) {
        for (EditorLocationListener<T> listener : listeners) {
            listener.locationChanged(location);
        }
    }

    public EditorLocation<T> getEditorLocation() {
        return null;
    }

    public String getXml() {
        return xmlDocument == null ? null : xmlDocument.getDocumentContent(EditorDocument.Format.XML).getContentAsString();
    }

    public void setLocation(EditorLocation<T> location) {
    }

    public void locationChanged(EditorLocation<T> location) {
    }

    public void syncUpdates() {
        if (!isActive() && editorDocumentChanged) {
            documentUpdated();
            editorDocumentChanged = false;
        }
    }

    public XmlEditor<T> getEditor() {
        return editor;
    }

    public void requestFocus() {
    }
}
