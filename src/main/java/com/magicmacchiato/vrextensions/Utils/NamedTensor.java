package com.magicmacchiato.vrextensions.Utils;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * A rows x columns x depth block of floats whose three axes are named by {@link NamedVector} schemas. All zeros when
 * created. Every stored value is kept within {@link #MIN}..{@link #MAX}; writes outside it are cut off. Vectors passed in or returned must belong to the schema of the matching axis (the same object, not just the
 * same length).
 * <p>
 * Saved by name, not by position: entries can be added to, removed from or reordered in a schema without breaking
 * stored data.
 */
public class NamedTensor {
    public static final float MIN = -1f;
    public static final float MAX = 1f;

    private final NamedVector rows;
    private final NamedVector columns;
    private final NamedVector depth;
    private final float[][][] values;

    public NamedTensor(NamedVector rows, NamedVector columns, NamedVector depth) {
        this.rows = rows;
        this.columns = columns;
        this.depth = depth;
        this.values = new float[rows.dimension()][columns.dimension()][depth.dimension()];
    }

    public float at(String row, String column, String layer) {
        return this.values[this.rows.indexOf(row)][this.columns.indexOf(column)][this.depth.indexOf(layer)];
    }

    public void set(String row, String column, String layer, float value) {
        this.values[this.rows.indexOf(row)][this.columns.indexOf(column)][this.depth.indexOf(layer)] = clamp(value);
    }

    /** One row applied to a column vector: element k of the result is the sum over c of {@code this[row][c][k] * x[c]}. */
    public NamedVector.Vector apply(String row, NamedVector.Vector x) {
        requireSchema(x, this.columns);
        float[][] matrix = this.values[this.rows.indexOf(row)];
        NamedVector.Vector result = this.depth.newVector();
        for (int c = 0; c < matrix.length; c++) {
            for (int k = 0; k < matrix[c].length; k++) result.VECTOR[k] += matrix[c][k] * x.VECTOR[c];
        }
        return result;
    }

    /** Adds {@code factor * x[c] * delta[k]} to every {@code this[row][c][k]}. Other rows do not change. */
    public void addOuter(String row, NamedVector.Vector x, NamedVector.Vector delta, float factor) {
        requireSchema(x, this.columns);
        requireSchema(delta, this.depth);
        float[][] matrix = this.values[this.rows.indexOf(row)];
        for (int c = 0; c < matrix.length; c++) {
            for (int k = 0; k < matrix[c].length; k++) matrix[c][k] = clamp(matrix[c][k] + factor * x.VECTOR[c] * delta.VECTOR[k]);
        }
    }

    /** Writes the tensor under {@code key} as nested row / column / depth tags. */
    public void save(CompoundTag tag, String key) {
        CompoundTag rowsTag = new CompoundTag();
        for (int r = 0; r < this.rows.dimension(); r++) {
            CompoundTag columnsTag = new CompoundTag();
            for (int c = 0; c < this.columns.dimension(); c++) {
                CompoundTag depthTag = new CompoundTag();
                for (int k = 0; k < this.depth.dimension(); k++) depthTag.putFloat(this.depth.name(k), this.values[r][c][k]);
                columnsTag.put(this.columns.name(c), depthTag);
            }
            rowsTag.put(this.rows.name(r), columnsTag);
        }
        tag.put(key, rowsTag);
    }

    /**
     * Reads what {@link #save} wrote. Entries that are not stored keep their current value, so set the starting values
     * before loading. Stored names that no schema has are ignored.
     */
    public void load(CompoundTag tag, String key) {
        CompoundTag rowsTag = tag.getCompound(key);
        for (int r = 0; r < this.rows.dimension(); r++) {
            CompoundTag columnsTag = rowsTag.getCompound(this.rows.name(r));
            for (int c = 0; c < this.columns.dimension(); c++) {
                CompoundTag depthTag = columnsTag.getCompound(this.columns.name(c));
                for (int k = 0; k < this.depth.dimension(); k++) {
                    String name = this.depth.name(k);
                    if (depthTag.contains(name, Tag.TAG_FLOAT)) this.values[r][c][k] = clamp(depthTag.getFloat(name));
                }
            }
        }
    }

    private static float clamp(float value) {
        return Math.max(MIN, Math.min(MAX, value));
    }

    private static void requireSchema(NamedVector.Vector vector, NamedVector schema) {
        if (vector.schema() != schema) {
            throw new IllegalArgumentException("Vector does not belong to this tensor axis.");
        }
    }
}
