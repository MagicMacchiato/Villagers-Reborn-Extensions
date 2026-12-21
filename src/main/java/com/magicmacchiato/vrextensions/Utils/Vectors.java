package com.magicmacchiato.vrextensions.Utils;

public class Vectors {
    public static final String[] SEMANTIC = {"friendly", "mean", "flirt", "joke"};
    public static final NamedVector SEMANTIC_VECTOR = new NamedVector(SEMANTIC);

    public static final String POSITIVENESS = "positiveness";
    public static final String EAGERNESS = "eagerness";
    public static final String SECURITY = "security";
    public static final String[] MOODS = {POSITIVENESS, EAGERNESS, SECURITY};
    public static final NamedVector MOOD_VECTOR = new NamedVector(MOODS);

    /** A meal and its weights. Order matches {@link #MOODS}: each element drives the mood axis at the same index. */
    public static final String[] FOOD = {"saturation", "preference", "fullness"};
    public static final NamedVector FOOD_VECTOR = new NamedVector(FOOD);
}
