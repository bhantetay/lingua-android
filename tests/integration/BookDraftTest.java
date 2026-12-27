package org.lingua.reader;

import org.json.*;
import org.lingua.reader.BookDraft.ChapterDraft;

public class BookDraftTest {
    public static void main(String[] args)throws Exception{
        BookDraft d=new BookDraft();
        ChapterDraft a=new ChapterDraft(),b=new ChapterDraft();
        d.chapters.add(a);d.chapters.add(b);
        a.original="\ufeff## **ภาษาไทย**\r\n\r\n\r\nอนาคต\n- one\n| table |";
        b.original=" \n\u200b";b.translation="A second chapter.";
        assert d.missing()==1;
        String before=a.original;
        a.clean(BookDraft.cleaned(a.original));
        assert a.original.equals("ภาษาไทย\n\nอนาคต\n- one\n| table |");
        assert BookDraft.sameContent(before,a.original);
        assert BookDraft.sameContent("an\nexample","an example");
        assert !BookDraft.sameContent("an example","new example");
        assert !BookDraft.sameContent("a cat!","a cat");
        assert !BookDraft.sameContent(" ","");
        assert BookDraft.cleaned("A **partial\nmarker**\n* bullet").equals("A **partial\nmarker**\n* bullet");
        assert d.displayTitle().equals("ภาษาไทย");
        b.original="บทที่สอง";b.title="Chapter 2";
        assert d.missing()==-1;
        d.author="Author";d.folder="Reading";d.active=1;d.fixedLanguage=true;d.details=true;
        BookDraft saved=d.snapshot();b.original="changed";
        BookDraft restored=BookDraft.read(new JSONObject(saved.json().toString()));
        assert restored.id.equals(d.id)&&restored.active==1&&restored.fixedLanguage&&restored.details;
        assert restored.chapters.get(1).original.equals("บทที่สอง");
        assert restored.chapters.get(1).translation.equals(b.translation);
        assert restored.folder.equals(d.folder)&&restored.author.equals(d.author);
        restored.chapters.get(0).restore();
        assert restored.chapters.get(0).original.equals(before);
        assert BookDraft.read(saved.json().put("cover","../other")).cover.isEmpty();
        assert BookDraft.suggestedTitle("a".repeat(51)+"🌿more").equals("a".repeat(51)+"…");
        assert BookDraft.language(StudyProfile.THAI,"සිංහල භාෂාව").equals("Sinhala");
        assert BookDraft.language(new StudyProfile("Sinhala","English"),"ภาษาไทย").equals("Thai");
        assert BookDraft.language(new StudyProfile("Pāli","English"),"ภาษาไทย").equals("Pāli");
        assert BookDraft.language(StudyProfile.THAI,"こんにちは世界").equals("Japanese");
        assert BookDraft.language(StudyProfile.THAI,"Le livre est dans une maison").equals("French");
        assert BookDraft.language(StudyProfile.THAI,"test").equals("Thai");
        System.out.println("Book drafts, chapter order, languages, title and cleanup passed");
    }
}
