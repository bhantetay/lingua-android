package org.lingua.reader;

public class LearnerReadingTest {
    public static void main(String[] args){
        assert LearnerReading.display("ต้อง","/tɔ̂ŋ/").equals("tâwng");
        assert LearnerReading.display("ยาก","/jâːk/").equals("yâak");
        assert LearnerReading.display("ง่ายๆ","/ŋâːj ŋâːj/").equals("ngâai ngâai");
        assert LearnerReading.display("โดยตรง","/doːj troŋ/").equals("dooi trong");
        assert LearnerReading.display("ยาก","/jaːk˥˩/").equals("yâak");
        assert LearnerReading.display("จะ","jà").equals("jà");
        assert LearnerReading.display("แก้ว","kɛ̂ɛw").equals("kâaew");
        assert LearnerReading.display("ไทย","≈ thay / thai").equals("≈ thay / thai");
        assert LearnerReading.display("English","/ŋ/").equals("/ŋ/");
        assert LearnerReading.search("ngâai").equals("ngaai");
    }
}
