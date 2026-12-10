package android.icu.text;

import java.text.CharacterIterator;

import android.icu.impl.RootCollation;

/**
 * android.icu.text.CollationElementIterator, written for the runtime: the elements of RootCollation for a text, each
 * a 32-bit order of a 16-bit primary (the root primary's group and the low 13 bits of its value), an 8-bit secondary
 * and an 8-bit tertiary weight.
 */
public final class CollationElementIterator {
    public final static int NULLORDER = 0xffffffff;
    public static final int IGNORABLE = 0;

    private final RuleBasedCollator collator;
    private String text = "";
    private int[] orders = new int[0], ends = new int[0];
    private int index;   // the next element

    CollationElementIterator(String source, RuleBasedCollator collator) {
        this.collator = collator;
        setText(source);
    }

    public final static int primaryOrder(int ce) { return (ce >>> 16) & 0xffff; }
    public final static int secondaryOrder(int ce) { return (ce >>> 8) & 0xff; }
    public final static int tertiaryOrder(int ce) { return ce & 0xff; }

    public int getOffset() {
        if (index == 0) return 0;
        return ends[index - 1];
    }

    public int next() {
        return index < orders.length ? orders[index++] : NULLORDER;
    }

    public int previous() {
        return index > 0 ? orders[--index] : NULLORDER;
    }

    public void reset() {
        index = 0;
    }

    public void setOffset(int newOffset) {
        index = 0;
        while (index < orders.length && ends[index] <= newOffset) index++;
    }

    public void setText(String source) {
        text = source;
        RootCollation.Elements e = RootCollation.elements(source, collator != null && collator.getNumericCollation());
        orders = new int[e.n];
        ends = new int[e.n];
        for (int i = 0; i < e.n; i++) {
            int p = e.p[i];
            int p16 = p == 0 ? 0 : ((p >>> 21) << 13) | (p & 0x1fff);
            orders[i] = p16 << 16 | (Math.min(e.s[i], 0xff) << 8) | Math.min(e.t[i], 0xff);
            ends[i] = e.end[i];
        }
        index = 0;
    }

    public void setText(UCharacterIterator source) {
        setText(source.getText());
    }

    public void setText(CharacterIterator source) {
        StringBuilder b = new StringBuilder();
        for (char c = source.first(); c != CharacterIterator.DONE; c = source.next()) b.append(c);
        setText(b.toString());
    }

    public int getMaxExpansion(int ce) {
        return 2;
    }

    @Override
    public boolean equals(Object that) {
        if (that == this) return true;
        if (!(that instanceof CollationElementIterator)) return false;
        CollationElementIterator o = (CollationElementIterator) that;
        return text.equals(o.text) && index == o.index && collator.equals(o.collator);
    }

    @Override
    public int hashCode() {
        return text.hashCode() ^ index;
    }
}
