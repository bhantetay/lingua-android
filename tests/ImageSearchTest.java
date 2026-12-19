package org.lingua.reader;

public class ImageSearchTest {
    public static void main(String[] args){
        String prefix="https://www.google.com/search?udm=2&q=";
        assert ImageSearch.google(" พระ ").equals(prefix+"%E0%B8%9E%E0%B8%A3%E0%B8%B0");
        assert ImageSearch.google("a &q=x#y+").equals(prefix+"a+%26q%3Dx%23y%2B");
        assert ImageSearch.page(ImageSearch.google("ผ้า"));
        assert !ImageSearch.page("https://www.google.com.example.org/search");
        assert ImageSearch.navigation("https://www.google.com/httpservice/retry/enablejs");
        assert !ImageSearch.navigation("https://www.google.com/url?url=example");
        assert !ImageSearch.navigation("http://www.google.com/search");
        assert !ImageSearch.navigation("https://www.google.com@example.org/search");
        assert ImageSearch.image("https://images.example.com/picture.jpg");
        assert ImageSearch.image("data:image/jpeg;base64,AAAA");
        for(String url:new String[]{"file:///tmp/a","content://a","https://localhost/a","https://127.0.0.1/a","https://x@y.org/a","https://example.org:80/","data:image/svg+xml;base64,AAAA"})
            assert !ImageSearch.image(url);
        for(String invalid:new String[]{"","  ","a".repeat(181)}){
            try{ImageSearch.google(invalid);throw new AssertionError();}
            catch(IllegalArgumentException expected){}
        }
    }
}
