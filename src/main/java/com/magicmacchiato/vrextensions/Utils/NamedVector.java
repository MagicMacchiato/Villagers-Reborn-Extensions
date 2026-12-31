package com.magicmacchiato.vrextensions.Utils;


import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class NamedVector {
    private final Map<String, Integer> NAME_MAP;
    private final int DIMENSION;
    private final String[] NAMES;

    public NamedVector(String[] names) {
        if (names == null) {
            throw new IllegalArgumentException("Names array cannot be null.");
        }
        NAME_MAP = new ConcurrentHashMap<>();
        this.DIMENSION = names.length;
        this.NAMES = names.clone();
        for (int i = 0; i < this.DIMENSION; i++) {
            NAME_MAP.put(names[i], i);
        }
    }

    public int dimension() {
        return this.DIMENSION;
    }

    public String name(int index) {
        return this.NAMES[index];
    }

    public int indexOf(String name) {
        Integer index = NAME_MAP.get(name);
        if (index == null) {
            throw new IllegalArgumentException("Name not found in vector schema: " + name);
        }
        return index;
    }

    public Vector newVector() {
        return new Vector();
    }

    public Vector newVector(float[] values) {
        if (values == null) {
            throw new IllegalArgumentException("Values array cannot be null.");
        }
        if (values.length > this.DIMENSION) {
            throw new IllegalArgumentException("Values length exceeds the vector dimension.");
        }
        return new Vector(values);
    }

    public class Vector {
        public final float[] VECTOR;

        public Vector() {
            this.VECTOR = new float[DIMENSION];
        }

        public Vector(float[] values) {
            this.VECTOR = new float[DIMENSION];
            System.arraycopy(values, 0, this.VECTOR, 0, Math.min(values.length, DIMENSION));
        }

        /** The names this vector was made with. */
        public NamedVector schema() {
            return NamedVector.this;
        }

        public float at(int index) {
            return this.VECTOR[index];
        }

        public float at(String name) {
            Integer index = NAME_MAP.get(name);
            if (index == null) {
                throw new IllegalArgumentException("Name not found in vector schema: " + name);
            }
            return this.VECTOR[index];
        }

        public void set(String name, float value) {
            Integer index = NAME_MAP.get(name);
            if (index == null) {
                throw new IllegalArgumentException("Name not found in vector schema: " + name);
            }
            this.VECTOR[index] = value;
        }

        public Vector copy() {
            return new Vector(this.VECTOR);
        }

        /** Element-wise {@code this + other}, as a new vector. */
        public Vector plus(Vector other) {
            requireSameDimension(other);
            Vector result = new Vector();
            for (int i = 0; i < DIMENSION; i++) result.VECTOR[i] = this.VECTOR[i] + other.VECTOR[i];
            return result;
        }

        /** Element-wise {@code this - other}, as a new vector. */
        public Vector minus(Vector other) {
            requireSameDimension(other);
            Vector result = new Vector();
            for (int i = 0; i < DIMENSION; i++) result.VECTOR[i] = this.VECTOR[i] - other.VECTOR[i];
            return result;
        }

        /**
         * Applies this vector as weights to {@code value}: {@code diag(this) x value}, so element i of the result is
         * {@code this[i] * value[i]}. Call as {@code weight.matmul(value)}. Neither input changes; the result uses the
         * names of {@code value}.
         */
        public Vector matmul(Vector value) {
            requireSameDimension(value);
            Vector result = value.copy();
            for (int i = 0; i < this.VECTOR.length; i++) result.VECTOR[i] *= this.VECTOR[i];
            return result;
        }

        /** Every element times {@code factor}, as a new vector. */
        public Vector scale(float factor) {
            Vector result = new Vector();
            for (int i = 0; i < DIMENSION; i++) result.VECTOR[i] = this.VECTOR[i] * factor;
            return result;
        }

        /** Every element limited to {@code [min, max]}, as a new vector. */
        public Vector clamp(float min, float max) {
            Vector result = new Vector();
            for (int i = 0; i < DIMENSION; i++) result.VECTOR[i] = Math.max(min, Math.min(max, this.VECTOR[i]));
            return result;
        }

        public float sum() {
            float sum = 0;
            for (float value : this.VECTOR) sum += value;
            return sum;
        }

        private void requireSameDimension(Vector other) {
            if (this.VECTOR.length != other.VECTOR.length) {
                throw new IllegalArgumentException("Vector dimensions do not match.");
            }
        }

        public float dot(Vector other) {
            if (this.VECTOR.length != other.VECTOR.length) {
                throw new IllegalArgumentException("Vector dimensions do not match.");
            }
            float sum = 0;
            for (int i = 0; i < this.VECTOR.length; i++) {
                sum += (this.VECTOR[i] * other.VECTOR[i]);
            }
            return sum;
        }
    }
}

