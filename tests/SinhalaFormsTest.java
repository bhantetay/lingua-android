package org.lingua.reader;

public class SinhalaFormsTest {
    public static void main(String[] args){
        assert SinhalaForms.bases("මෙහෙවරක්").contains("මෙහෙවර");
        assert SinhalaForms.bases("ගෙදරට").contains("ගෙදර");
        assert SinhalaForms.bases("පොතකට").get(0).equals("පොත");
        assert SinhalaForms.bases("පොතකින්").contains("පොත");
        assert SinhalaForms.bases("මේ පොතක්").isEmpty();
        assert SinhalaForms.bases("abcක්").isEmpty();
        assert SinhalaForms.bases("රට").isEmpty();
    }
}
