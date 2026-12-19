package fr.blocinfini.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Liste pondérée : chaque élément a un poids, on tire au hasard selon les poids. */
public final class Weighted<T> {
    private final List<T> items = new ArrayList<>();
    private final List<Double> weights = new ArrayList<>();
    private double total;

    public void add(T item, double weight) {
        if (weight <= 0) return;
        items.add(item);
        weights.add(weight);
        total += weight;
    }

    public boolean isEmpty() { return items.isEmpty(); }
    public int size() { return items.size(); }
    public double total() { return total; }
    public List<T> items() { return items; }
    public double weight(int i) { return weights.get(i); }

    public T pick() {
        if (items.isEmpty()) return null;
        double r = ThreadLocalRandom.current().nextDouble(total);
        for (int i = 0; i < items.size(); i++) {
            r -= weights.get(i);
            if (r < 0) return items.get(i);
        }
        return items.get(items.size() - 1);
    }
}
