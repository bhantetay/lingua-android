package org.lingua.reader;

public class PictureAlbumTest {
    public static void main(String[] args){
        PictureAlbum legacy=new PictureAlbum("first","","");
        assert legacy.current().equals("first");
        PictureAlbum album=new PictureAlbum("second","first,second,third","third");
        assert album.current().equals("third");
        assert album.remainingMain().equals("second");
        album.turn(1);assert album.current().equals("first");
        album.turn(-1);assert album.current().equals("third");
        album.names.remove(album.index);assert album.remainingMain().equals("second");
        album.names.remove("second");assert album.remainingMain().equals("first");
        album.names.clear();assert album.remainingMain().isEmpty();
        assert new PictureAlbum("second","first,second","").current().equals("second");
    }
}
