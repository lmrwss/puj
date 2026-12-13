package jeepsync.ui;

import javax.swing.table.DefaultTableModel;

/** Table rows the user can select but not type into. */
public class ReadOnlyTableModel extends DefaultTableModel {

    private static final long serialVersionUID = 1L;

    /** A table with these columns. */
    public ReadOnlyTableModel(String... columns) {
        super(columns, 0);
    }

    /** No cell can be edited. */
    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
