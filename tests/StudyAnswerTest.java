package org.lingua.reader;

public class StudyAnswerTest {
    public static void main(String[] args){
        for(String action:new String[]{"Explanation","Definitions","Explanation (en)","Definitions (en)"}){
            assert StudyAnswer.applies("Gemini",action);
            assert !StudyAnswer.applies("OpenRouter",action);
            String prompt=StudyAnswer.instruction(action,"Answer in English.");
            assert prompt.startsWith("Answer in English.")&&prompt.contains("No headings");
            assert prompt.contains(StudyAnswer.definitions(action)?"One line per sense":"three plain lines");
        }
        assert !StudyAnswer.applies("Gemini","Translation");
        assert !StudyAnswer.applies("Gemini","custom:Definitions");
        String legacy="The Thai word **อ่าน** can be defined as follows:\r\n\r\n*   **To read:** Interpret writing.\n  * **To read aloud:** Speak written words.";
        String clean=StudyAnswer.clean(legacy);
        assert clean.equals("To read: Interpret writing.\nTo read aloud: Speak written words.") : clean;
        assert StudyAnswer.clean(clean).equals(clean);
        assert WordSenses.lines("Gemini",clean).size()==2;
        String example="to read\nIt describes reading a story.\nอ่านเรื่องสั้น — read a short story";
        assert StudyAnswer.clean(example).equals(example);
        assert StudyAnswer.clean("### Explanation\n**to read**\nIn your provided context:\n* _อ่าน_").equals("to read\nอ่าน");
        assert StudyAnswer.clean("1. **Read** — understand text\n2) *Recite* — read aloud").equals("Read — understand text\nRecite — read aloud");
        assert StudyAnswer.clean("***\n* ** **\n").isEmpty();
        assert StudyAnswer.clean("**null**").isEmpty();
        assert StudyAnswer.clean("a_b and C#").equals("a_b and C#");
        assert StudyAnswer.pair("อ่าน — read")[1].equals("read");
        assert StudyAnswer.pair("One sentence.").length==1;
        assert StudyAnswer.pair("อ่าน — read — aloud")[1].equals("read — aloud");
        System.out.println("Gemini prompts, legacy answers, Thai phrases and sense selection passed");
    }
}
