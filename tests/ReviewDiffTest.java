package org.lingua.reader;

public class ReviewDiffTest {
    static ReviewDiff test(String old,String next){
        ReviewDiff d=new ReviewDiff(old,next);
        assert (d.left+d.oldValue+d.right).equals(old);
        assert (d.left+d.newValue+d.right).equals(next);
        for(String part:new String[]{d.oldValue,d.newValue,d.shortLeft,d.shortRight})
            assert part.codePoints().noneMatch(cp->cp>=0xd800&&cp<=0xdfff);
        return d;
    }
    public static void main(String[] args){
        String left="คำว่า น้ำ · මෙය · atthāya · 🌱 ".repeat(6);
        String right="🌙 ".repeat(25);
        ReviewDiff d=test(left+"จาน"+right,left+"ชาม"+right);
        assert d.shortened()&&d.oldValue.equals("จาน")&&d.newValue.equals("ชาม");
        assert d.shortLeft.startsWith("…")&&d.shortRight.endsWith("…");
        assert test("a\u0301","a\u0302").oldValue.equals("a\u0301");
        assert test("🌕","🌒").oldValue.equals("🌕");
        assert test("a","a ").oldValue.isEmpty();
        assert test("","new").newValue.equals("new");
        assert test("clear","").newValue.isEmpty();
        String prefix="The ordinary verb for eating food. กิน also combines with ";
        String suffix=" followed by a short note about another example.";
        ReviewDiff prose=test(prefix+"tea"+suffix,prefix+"wine"+suffix);
        assert prose.shortLeft.startsWith("…food.") : prose.shortLeft;
        assert prose.shortRight.endsWith("about…") : prose.shortRight;
        assert !test("","").shortened();
    }
}
