package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.JViewport;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;

final class DataTable<T> extends JPanel {
    record Column<T>(String label, int width, Class<?> type, Function<T, ?> value) {}

    enum Occupancy {
        AVAILABLE, BOOKED;

        @Override public String toString() {
            return this == AVAILABLE ? "Available" : "Booked";
        }
    }

    private final Model model;
    private final JTable table;
    private final TableRowSorter<Model> sorter;
    private final JLabel count = Theme.muted("");
    private List<T> rows = List.of();
    private String emptyMessage = "No records to display.";
    private boolean replacing;
    private int hoverRow = -1;

    @SafeVarargs
    DataTable(String name, Column<T>... columns) {
        super(new BorderLayout());
        setBackground(Theme.WHITE);
        setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        setMinimumSize(new Dimension(0, 78));
        model = new Model(List.of(columns));
        table = new JTable(model) {
            @Override
            protected JTableHeader createDefaultTableHeader() {
                return new JTableHeader(getColumnModel()) {
                    @Override public Dimension getPreferredSize() {
                        return new Dimension(super.getPreferredSize().width, 32);
                    }
                };
            }

            @Override
            public boolean getScrollableTracksViewportWidth() {
                if (getParent() instanceof JViewport viewport) {
                    int minimum = java.util.Collections.list(getColumnModel().getColumns()).stream()
                            .mapToInt(javax.swing.table.TableColumn::getMinWidth).sum();
                    return viewport.getWidth() >= minimum;
                }
                return super.getScrollableTracksViewportWidth();
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                if (getRowCount() == 0) {
                    graphics.setFont(Theme.font(14, Font.PLAIN));
                    graphics.setColor(Theme.MUTED);
                    int x = Math.max(10, (getWidth() - graphics.getFontMetrics().stringWidth(emptyMessage)) / 2);
                    graphics.drawString(emptyMessage, x, Math.max(24, Math.min(getHeight() / 2, 72)));
                }
            }

            @Override
            public String getToolTipText(MouseEvent event) {
                int row = rowAtPoint(event.getPoint());
                int column = columnAtPoint(event.getPoint());
                if (row < 0 || column < 0) {
                    return null;
                }
                Object value = getValueAt(row, column);
                String text = display(value);
                Component renderer = prepareRenderer(getCellRenderer(row, column), row, column);
                boolean clipped = renderer.getPreferredSize().width > getColumnModel().getColumn(column).getWidth()
                        || renderer instanceof JLabel label && !text.equals(label.getText());
                return clipped && text.regionMatches(true, 0, "<html", 0, 5) ? "\u200B" + text : clipped ? text : null;
            }
        };
        table.getAccessibleContext().setAccessibleName(name);
        table.setName(name);
        table.setBackground(Theme.WHITE);
        table.setForeground(Theme.CHARCOAL);
        table.setSelectionBackground(Theme.PALE);
        table.setSelectionForeground(Theme.CHARCOAL);
        table.setRowHeight(29);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setToolTipText("");
        MouseAdapter hover = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                hover(table.rowAtPoint(event.getPoint()));
            }

            @Override public void mouseExited(MouseEvent event) {
                hover(-1);
            }
        };
        table.addMouseMotionListener(hover);
        table.addMouseListener(hover);
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        sorter.addRowSorterListener(event -> {
            hover(-1);
            updateCount();
        });

        var header = table.getTableHeader();
        header.setReorderingAllowed(false);
        var defaultHeader = header.getDefaultRenderer();
        header.setDefaultRenderer((source, value, selected, focus, row, column) -> {
            Component component = defaultHeader.getTableCellRendererComponent(source, value, selected, focus, row, column);
            if (component instanceof JLabel label) {
                label.setBackground(Theme.IVORY);
                label.setForeground(Theme.MUTED);
                label.setFont(Theme.font(13, Font.BOLD));
                label.setHorizontalAlignment(Number.class.isAssignableFrom(columns[column].type())
                        ? SwingConstants.TRAILING : SwingConstants.LEADING);
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.inset(0, 10, 0, 6)));
            }
            return component;
        });
        for (int index = 0; index < columns.length; index++) {
            var column = table.getColumnModel().getColumn(index);
            column.setPreferredWidth(columns[index].width());
            column.setMinWidth((int) (columns[index].width() * 0.86));
            column.setCellRenderer(new Cell());
            if (columns[index].type() == Number.class) {
                sorter.setComparator(index, java.util.Comparator.comparingDouble(Number::doubleValue));
            }
        }

        var scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.WHITE);
        Theme.scrollBar(scroll.getVerticalScrollBar());
        Theme.scrollBar(scroll.getHorizontalScrollBar());
        count.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER), Theme.inset(6, 10, 6, 8)));
        add(scroll, BorderLayout.CENTER);
        add(count, BorderLayout.SOUTH);
        updateCount();
    }

    static <T> Column<T> col(String title, int width, Function<T, ?> value) {
        return new Column<>(title, width, String.class, value);
    }

    static <T> Column<T> num(String title, int width, Function<T, ? extends Number> value) {
        return new Column<>(title, width, Number.class, value);
    }

    static <T> Column<T> money(String title, int width, Function<T, BigDecimal> value) {
        return new Column<>(title, width, BigDecimal.class, value);
    }

    static <T> Column<T> time(String title, int width, Function<T, LocalDateTime> value) {
        return new Column<>(title, width, LocalDateTime.class, value);
    }

    void setRows(List<T> data) {
        replacing = true;
        try {
            rows = List.copyOf(data);
            table.clearSelection();
            model.fireTableDataChanged();
        } finally {
            replacing = false;
        }
        updateCount();
    }

    void setEmptyMessage(String message) {
        emptyMessage = message;
        updateCount();
        table.repaint();
    }

    JTable component() {
        return table;
    }

    T selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : rows.get(table.convertRowIndexToModel(row));
    }

    void selectMatching(Predicate<T> predicate) {
        for (int row = 0; row < table.getRowCount(); row++) {
            if (predicate.test(rows.get(table.convertRowIndexToModel(row)))) {
                table.setRowSelectionInterval(row, row);
                return;
            }
        }
    }

    void selectFirst() {
        if (table.getRowCount() > 0) {
            table.setRowSelectionInterval(0, 0);
        }
    }

    void filter(Predicate<T> predicate) {
        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends Model, ? extends Integer> entry) {
                return predicate.test(rows.get(entry.getIdentifier()));
            }
        });
        updateCount();
    }

    void onSelection(Consumer<T> action) {
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !replacing) {
                action.accept(selected());
            }
        });
    }

    void onOpen(Consumer<T> action) {
        Runnable open = () -> {
            T value = selected();
            if (value != null) {
                action.accept(value);
            }
        };
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && table.rowAtPoint(event.getPoint()) >= 0) {
                    open.run();
                }
            }
        });
        table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "open-record");
        table.getActionMap().put("open-record", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                open.run();
            }
        });
    }

    private void hover(int row) {
        if (row != hoverRow) {
            int previous = hoverRow;
            hoverRow = row;
            repaintRow(previous);
            repaintRow(row);
        }
    }

    private void repaintRow(int row) {
        if (row >= 0 && row < table.getRowCount()) {
            table.repaint(0, row * table.getRowHeight(), table.getWidth(), table.getRowHeight());
        }
    }

    private void updateCount() {
        int visible = table.getRowCount();
        String text = visible == 0 ? emptyMessage
                : visible == rows.size() ? visible + (visible == 1 ? " record" : " records")
                : visible + " of " + rows.size() + " records";
        count.setText(text);
    }

    private static String display(Object value) {
        return switch (value) {
            case null -> "—";
            case BigDecimal amount -> Format.money(amount);
            case LocalDateTime time -> Format.DATE_TIME.format(time);
            case Occupancy occupancy -> occupancy.toString();
            case com.kabarbershop.model.AppointmentStatus status -> Format.status(status);
            case Double decimal -> String.format(Locale.ENGLISH, "%.1f", decimal);
            default -> value.toString();
        };
    }

    private final class Model extends AbstractTableModel {
        private final List<Column<T>> columns;

        Model(List<Column<T>> columns) {
            this.columns = columns;
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.size(); }
        @Override public String getColumnName(int column) { return columns.get(column).label(); }
        @Override public Class<?> getColumnClass(int column) { return columns.get(column).type(); }
        @Override public Object getValueAt(int row, int column) {
            return columns.get(column).value().apply(rows.get(row));
        }
    }

    private final class Cell extends DefaultTableCellRenderer {
        Cell() {
            putClientProperty("html.disable", true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, display(value), selected, focused, row, column);
            boolean status = value instanceof Occupancy || value instanceof com.kabarbershop.model.AppointmentStatus;
            setFont(Theme.font(14, status ? Font.BOLD : Font.PLAIN));
            if (value instanceof LocalDateTime time && getFontMetrics(getFont()).stringWidth(getText()) + 20
                    > table.getColumnModel().getColumn(column).getWidth()) {
                setText(Format.COMPACT_DATE_TIME.format(time));
            }
            setHorizontalAlignment(value instanceof Number ? SwingConstants.TRAILING : SwingConstants.LEADING);
            setBackground(selected ? Theme.PALE : row == hoverRow ? Theme.HOVER : row % 2 == 0 ? Theme.WHITE : Theme.STRIPE);
            setForeground(ink(value));
            setBorder(focused ? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.OLIVE),
                    Theme.inset(0, 7, 0, 7)) : Theme.inset(0, 8, 0, 8));
            return this;
        }

        private Color ink(Object value) {
            if (value instanceof Occupancy occupancy) {
                return occupancy == Occupancy.AVAILABLE ? Theme.OLIVE : Theme.MUTED;
            }
            if (value instanceof com.kabarbershop.model.AppointmentStatus status) {
                return switch (status) {
                    case COMPLETED -> Theme.OLIVE;
                    case UPCOMING -> new Color(0x32516B);
                    case CANCELED -> Theme.ALERT;
                    case NOT_ATTENDED -> new Color(0x6B4A2D);
                };
            }
            return Theme.CHARCOAL;
        }
    }
}
