package org.lingua.reader;

/** Stable reading colours. Movement and time of day never modulate the ink. */
final class AtmospherePalette {
    // Canvas, surfaces, body, translation, buttons, saved, learned, highlight, rule.
    static final AtmospherePalette GROVE=new AtmospherePalette(
        0xff111917,0xff1b2421,0xffeeeede,0xffbbc9ba,0xffc6d994,0xffffdb8c,0xffa8d5c3,0xff344637,0xff34413b);
    static final AtmospherePalette AMBER=new AtmospherePalette(
        0xff191712,0xff24211a,0xfff3ecd8,0xffcec3ac,0xffeac182,0xffffdf8e,0xffbdd4b0,0xff504029,0xff433c30);
    static final AtmospherePalette FERN=new AtmospherePalette(
        0xff0f1916,0xff192620,0xffe5efdf,0xffb6cbbd,0xffabd8ac,0xffe7de8e,0xff9bd9c7,0xff2b4838,0xff32443b);
    static final AtmospherePalette GALAXY=new AtmospherePalette(
        0xff101321,0xff191d30,0xffebeafa,0xffbfc4e0,0xffc2bcff,0xffffd494,0xffa9d8f0,0xff393e63,0xff343953);
    static final AtmospherePalette STARLIGHT=new AtmospherePalette(
        0xff13171c,0xff1c2229,0xffe9eef3,0xffbcc9d5,0xffb1d2f0,0xfff5ddb1,0xffaedbd7,0xff314557,0xff333e49);
    static final AtmospherePalette LIBRARY=new AtmospherePalette(
        0xff1c1716,0xff28211f,0xfff5e7d0,0xffd1bfae,0xffefbf88,0xffffdb91,0xffc3d3b9,0xff523b2b,0xff493932);
    static final AtmospherePalette MOONLIGHT=new AtmospherePalette(
        0xff101824,0xff1a2432,0xffedf0f5,0xffc0cee0,0xffbad6f6,0xffffdb9b,0xffabdbd8,0xff31445a,0xff303f52);

    final int background,surface,text,translation,buttons,saved,learned,highlight,line;

    private AtmospherePalette(int background,int surface,int text,int translation,int buttons,
                              int saved,int learned,int highlight,int line){
        this.background=background;this.surface=surface;this.text=text;this.translation=translation;
        this.buttons=buttons;this.saved=saved;this.learned=learned;this.highlight=highlight;this.line=line;
    }
    int role(String role){
        return switch(role){
            case "Background" -> background;
            case "Translation" -> translation;
            case "Saved words" -> saved;
            case "Learned words" -> learned;
            case "Buttons" -> buttons;
            case "Highlighting" -> highlight;
            default -> text;
        };
    }
}
