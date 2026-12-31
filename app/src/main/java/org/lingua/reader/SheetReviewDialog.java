package org.lingua.reader;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import org.json.*;
import java.util.*;
import org.lingua.reader.ReviewPlan.Filter;
import org.lingua.reader.ReviewQueue.Change;
import static org.lingua.reader.ReviewQueue.*;
import static org.lingua.reader.ReviewPlan.*;

/** One window throughout review. Each page owns its scroll position and a stationary action area. */
final class SheetReviewDialog extends Dialog {
    interface Actions {
        void save();
        boolean ready();
        void confirm();
    }
    private static final int INK=0xfff0f0f4,MUTED=Design.DARK_MUTED,DIM=0xff959daa,BLUE=0xffadcafa,
        GREEN=0xff99d2b5,AMBER=0xffe8bc8f,RED=0xffedb1af,LINE=0x14ffffff,
        CARD=0xff23262d,PANEL=0xff24272e,INSET=0xff191b21;
    private final MainActivity host;
    private final ReviewPlan plan;
    private final StudyProfile pair;
    private final Actions actions;
    private final LinearLayout shell;
    private final Configuration config;
    private final int side;
    private final boolean narrow,compact;
    private final Overview overview;
    private Page active;
    private boolean submitting;

    SheetReviewDialog(MainActivity host,StudyProfile pair,ReviewPlan plan,Actions actions){
        super(host);
        this.host=host;this.pair=pair;this.plan=plan;this.actions=actions;
        config=host.getResources().getConfiguration();
        narrow=config.screenWidthDp/config.fontScale<345;
        compact=config.screenHeightDp<520;
        side=config.screenWidthDp<=350?12:16;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        shell=column();
        GradientDrawable background=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff202228,0xff191c22});
        float r=dp(25);
        background.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        background.setStroke(dp(1),0x13ffffff);
        shell.setBackground(background);
        shell.setClipToOutline(true);
        if(!compact)add(shell,grip());
        setContentView(shell);
        overview=new Overview();
        showPage(overview);
    }
    int preferredHeight(){
        int height=host.getResources().getDisplayMetrics().heightPixels;
        return compact?height:Math.min(dp(920),Math.round(height*.884f));
    }
    private View grip(){
        FrameLayout target=new FrameLayout(host){
            float start;
            @Override public boolean onTouchEvent(MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:shell.animate().cancel();start=e.getRawY();break;
                    case MotionEvent.ACTION_MOVE:shell.setTranslationY(Math.max(0,e.getRawY()-start));break;
                    case MotionEvent.ACTION_UP:
                        if(e.getRawY()-start>dp(78)){dismiss();return true;}
                        if(Math.abs(e.getRawY()-start)<ViewConfiguration.get(host).getScaledTouchSlop())performClick();
                        shell.animate().translationY(0).setDuration(140);break;
                    case MotionEvent.ACTION_CANCEL:shell.setTranslationY(0);break;
                }
                return true;
            }
            @Override public boolean performClick(){return super.performClick();}
        };
        target.setMinimumHeight(dp(18));
        target.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View handle=new View(host);handle.setBackground(surface(0x30ffffff,2,0));
        target.addView(handle,new FrameLayout.LayoutParams(dp(34),dp(4),Gravity.CENTER));
        return target;
    }
    private void showPage(Page page){
        if(active!=null){
            if(getCurrentFocus() instanceof EditText)
                host.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(shell.getWindowToken(),0);
            shell.removeView(active.root);
        }
        active=page;
        shell.addView(page.root,new LinearLayout.LayoutParams(-1,0,1));
        if(Build.VERSION.SDK_INT>=28)shell.setAccessibilityPaneTitle(page.title);
        page.root.requestFocus();
    }
    @Override public void onBackPressed(){
        if(active.parent!=null)showPage(active.parent);else dismiss();
    }
    private class Page {
        final Page parent;
        final String title;
        final LinearLayout root=column(),content=column(),footer=column();
        final ScrollView scroll=new ScrollView(host);
        Page(Page parent,String title,String subtitle){
            this.parent=parent;this.title=title;
            root.setFocusableInTouchMode(true);
            LinearLayout top=row(),heading=column();
            pad(top,parent==null?side+1:12,compact?0:3,11,compact?0:9);
            if(parent!=null){top.addView(iconButton("back","Back",SheetReviewDialog.this::onBackPressed));gap(top,5);}
            TextView name=txt(title,compact||narrow?17:20,INK,true);
            name.setLetterSpacing(-.018f);
            if(Build.VERSION.SDK_INT>=28)name.setAccessibilityHeading(true);
            add(heading,name);
            if(!compact){gap(heading,2);add(heading,limit(txt(subtitle,11,MUTED,false),2));}
            weight(top,heading);top.addView(iconButton("close","Close review",SheetReviewDialog.this::dismiss));
            add(root,top);rule(root);
            scroll.setVerticalScrollBarEnabled(false);
            pad(content,side+1,14,side+1,22);
            scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
            root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            rule(root);
            footer.setBackgroundColor(0xff1b1e25);
            pad(footer,side+1,compact?4:12,side+1,compact?4:13);
            // Only a short landscape window or oversized text should need to scroll the controls.
            ScrollView dock=new ScrollView(host){
                @Override protected void onMeasure(int w,int h){
                    int cap=Math.max(dp(52),MeasureSpec.getSize(h)-dp(86));
                    super.onMeasure(w,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));
                }
            };
            dock.addView(footer,new ScrollView.LayoutParams(-1,-2));
            add(root,dock);
        }
        void commit(String name,boolean danger,Runnable run){
            add(footer,primary(name,danger,run));
        }
    }

    private int dp(float value){return Math.round(host.getResources().getDisplayMetrics().density*value);}
    private void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    private LinearLayout column(){LinearLayout v=new LinearLayout(host);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(host);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private void add(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(-1,-2));}
    private void weight(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    private void gap(LinearLayout parent,int amount){parent.addView(new Space(host),dp(amount),dp(amount));}
    private void rule(LinearLayout parent){View line=new View(host);line.setBackgroundColor(LINE);parent.addView(line,-1,dp(1));}
    private GradientDrawable surface(int fill,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));
        if(stroke!=0)g.setStroke(dp(1),stroke);
        return g;
    }
    private LinearLayout panel(int fill,int radius,int stroke){
        LinearLayout box=column();box.setBackground(surface(fill,radius,stroke));return box;
    }
    private TextView txt(String s,float size,int color,boolean strong){
        TextView t=new TextView(host);
        t.setTextSize(size);t.setTextColor(color);
        boolean thai=EditorialType.hasThai(s);
        t.setTypeface(strong?host.type().face(thai?"thai_looped":"latin_sans",thai?500:650):host.type().ui(s,false));
        t.setIncludeFontPadding(Build.VERSION.SDK_INT<28||thai);
        if(Build.VERSION.SDK_INT>=28)t.setFallbackLineSpacing(true);
        if(Build.VERSION.SDK_INT>=29)t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
        t.setLineSpacing(0,1.06f);
        t.setText(s);
        return t;
    }
    private TextView limit(TextView t,int lines){t.setMaxLines(lines);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
    private static final View.AccessibilityDelegate BUTTON=new View.AccessibilityDelegate(){
        @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(v,info);
            info.setClassName(Button.class.getName());
        }
    };
    private void tap(View view,GradientDrawable bg,int radius,Runnable run){
        view.setAccessibilityDelegate(BUTTON);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x20ffffff),bg,surface(Color.WHITE,radius,0)));
        view.setFocusable(true);view.setOnClickListener(v->{if(v.isEnabled()&&isShowing())run.run();});
    }
    private TextView button(String title,int size,int color,Runnable run){
        TextView t=txt(title,size,color,true);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setMinWidth(dp(48));
        tap(t,null,10,run);
        return t;
    }
    private TextView primary(String name,boolean danger,Runnable run){
        TextView t=button(name,15,danger?0xff44201e:0xff152238,run);
        t.setMinHeight(dp(51));pad(t,10,9,10,9);
        tap(t,surface(danger?RED:BLUE,12,0),12,run);
        return t;
    }
    private void secondary(LinearLayout bar,String title,Runnable run){
        if(bar.getChildCount()>0)gap(bar,8);
        TextView t=button(title,14,INK,run);
        tap(t,surface(0,11,0x20ffffff),11,run);pad(t,4,5,4,5);
        weight(bar,t);
    }
    private View icon(String name,int color){
        if(!name.equals("phone")&&!name.equals("link"))return host.new Glyph(name,color);
        View v=new View(host){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                c.save();c.scale(getWidth()/24f,getHeight()/24f);
                pen.setColor(color);pen.setStrokeWidth(1.8f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStyle(Paint.Style.STROKE);
                if(name.equals("phone")){
                    c.drawRoundRect(5.5f,2,18.5f,22,2,2,pen);c.drawLine(11,18.5f,13,18.5f,pen);
                }else{
                    c.rotate(-45,12,12);
                    c.drawArc(0,7,10,17,90,180,false,pen);c.drawArc(14,7,24,17,-90,180,false,pen);
                    for(int i=7;i<=17;i+=10){c.drawLine(5,i,9,i,pen);c.drawLine(15,i,19,i,pen);}
                    c.drawLine(7,12,17,12,pen);
                }
                c.restore();
            }
        };
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;
    }
    private void glyph(LinearLayout parent,String name,int color,int size){parent.addView(icon(name,color),dp(size),dp(size));}
    private View iconButton(String name,String description,Runnable run){
        LinearLayout box=row();box.setMinimumWidth(dp(48));box.setMinimumHeight(dp(48));box.setGravity(Gravity.CENTER);
        glyph(box,name,MUTED,20);box.setContentDescription(description);tap(box,null,10,run);return box;
    }
    private View tag(String title,int color,String symbol){
        LinearLayout tag=row();
        tag.setBackground(surface((color&0xffffff)|(color==MUTED?0x10000000:0x19000000),6,0));
        pad(tag,7,4,7,4);
        if(symbol!=null){glyph(tag,symbol,color,12);gap(tag,4);}
        TextView label=txt(title,10,color==MUTED?0xffc0c5cf:color,true);
        label.setMaxWidth(dp(104));tag.addView(label);
        return tag;
    }
    private View kind(Change c){
        if(c.removal)return tag("Removal",AMBER,"archive");
        if(c.added())return tag("New meaning",GREEN,null);
        return tag("Edit",BLUE,null);
    }
    private TextView note(String s){
        TextView t=txt(s,12,MUTED,false);t.setLineSpacing(dp(2),1f);return t;
    }
    private View info(String symbol,String lead,String description,boolean warning){
        LinearLayout block=row();block.setGravity(Gravity.TOP);
        block.setBackground(surface(warning?0x0de8bc8f:0x0cabc8f5,11,warning?0x2be8bc8f:0x1aabc8f5));
        pad(block,11,10,11,10);glyph(block,symbol,warning?AMBER:BLUE,17);gap(block,9);
        String value=lead+(lead.isEmpty()?"":" ")+description;
        TextView t=txt(value,12,warning?0xffdcc6b3:0xffb9c7dc,false);t.setLineSpacing(dp(2),1f);
        if(!lead.isEmpty()){
            SpannableString rich=new SpannableString(value);
            rich.setSpan(new ForegroundColorSpan(warning?AMBER:0xffc6dafa),0,lead.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            rich.setSpan(new StyleSpan(Typeface.BOLD),0,lead.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(rich);
        }
        weight(block,t);return block;
    }
    private static String units(int count,String noun){return count+" "+noun+(count==1?"":"s");}
    private String field(int col){
        switch(col){
            case 0:return "Headword";
            case 1:return "Reading";
            case 2:return "Translation";
            case 20:if(!pair.thai())return "Standard equivalent";break;
        }
        return DictionarySync.HEADER[col];
    }
    private static String changed(Change c){return units(c.fields.length(),c.added()?"field":"changed field");}
    private static String join(String... parts){
        StringJoiner result=new StringJoiner(" · ");
        for(String part:parts)if(!part.isEmpty())result.add(part);
        return result.toString();
    }
    private static String reading(Change c){
        String value=surviving(c).optString(1);
        return "-".equals(value)?"":value;
    }
    private LinearLayout pager(int start,int total,java.util.function.IntConsumer move){
        LinearLayout bar=row();
        if(start>0)bar.addView(button("Previous",13,BLUE,()->move.accept(start-PAGE)));
        TextView range=txt((start+1)+"–"+Math.min(start+PAGE,total)+" of "+total,12,MUTED,false);
        range.setGravity(Gravity.CENTER);weight(bar,range);
        if(start+PAGE<total)bar.addView(button("Next",13,BLUE,()->move.accept(start+PAGE)));
        return bar;
    }
    private final class Overview extends Page {
        final Map<Filter,TextView> filters=new EnumMap<>(Filter.class);
        final LinearLayout list=column();
        final List<Runnable> markers=new ArrayList<>();
        final TextView bulk,chosen,phone,sheets,review;
        Filter filter=Filter.ALL;
        int start;
        Overview(){
            super(null,"Review changes",pair.label()+" · Google Sheets");
            LinearLayout intro=row(),title=column();
            TextView count=txt(units(plan.words,"word")+(narrow?"":" to review"),narrow?19:23,INK,true);
            count.setLetterSpacing(-.025f);add(title,count);
            if(!narrow){gap(title,5);add(title,note("Choose which changes to apply."));}
            weight(intro,title);gap(intro,6);
            bulk=button("",13,BLUE,()->{plan.selectEdits();save();});
            bulk.setMaxWidth(dp(112));
            if(plan.edits+plan.added>0)intro.addView(bulk);
            gap(content,3);add(content,intro);gap(content,11);
            LinearLayout stats=row();stats.setBackground(surface(PANEL,13,LINE));stats.setGravity(Gravity.TOP);
            stat(stats,plan.added,"New meanings",INK);stat(stats,plan.edits,"Edits",BLUE);stat(stats,plan.removals,"Removals",AMBER);
            add(content,stats);gap(content,2);
            HorizontalScrollView strip=new HorizontalScrollView(host);strip.setHorizontalScrollBarEnabled(false);
            LinearLayout chips=row();strip.addView(chips);
            chip(chips,Filter.ALL,"All "+plan.rows.size());
            if(plan.added>0)chip(chips,Filter.NEW,"New "+plan.added);
            chip(chips,Filter.EDITS,"Edits "+plan.edits);chip(chips,Filter.REMOVALS,"Removals "+plan.removals);
            chip(chips,Filter.CHOSEN,"Chosen "+plan.chosen);
            add(content,strip);gap(content,3);add(content,list);
            String hint=plan.added>0&&plan.edits>0?"Select edits includes new meanings. ":"";
            if(plan.removals>0)hint+="Review removals separately. ";
            if(!plan.linked.isEmpty())hint+="Linked meanings are decided together. ";
            add(content,note(hint+"Nothing changes until you confirm."));
            LinearLayout line=narrow?column():row(),flow=row();
            chosen=txt("",12,INK,true);phone=txt("",11.5f,MUTED,false);sheets=txt("",11.5f,MUTED,false);
            if(narrow){add(line,chosen);gap(line,4);}else weight(line,chosen);
            glyph(flow,"phone",BLUE,13);gap(flow,4);flow.addView(phone);gap(flow,12);
            glyph(flow,"table-2",BLUE,13);gap(flow,4);flow.addView(sheets);
            if(narrow)add(line,flow);else line.addView(flow);
            add(footer,line);gap(footer,10);
            review=primary("Review choices",false,()->{if(actions.ready())showPage(new Confirmation());});
            add(footer,review);
            render();update();
        }
        void stat(LinearLayout stats,int value,String label,int color){
            LinearLayout cell=column();pad(cell,10,9,6,10);
            add(cell,txt(""+value,19,color,true));gap(cell,5);add(cell,txt(label,11,MUTED,false));weight(stats,cell);
        }
        void chip(LinearLayout bar,Filter key,String name){
            if(bar.getChildCount()>0)gap(bar,6);
            LinearLayout target=row();target.setMinimumHeight(dp(48));
            TextView t=txt(name,12,MUTED,false);t.setGravity(Gravity.CENTER);pad(t,12,7,12,7);
            filters.put(key,t);target.addView(t);bar.addView(target);
            tap(target,null,20,()->{if(key!=filter){filter=key;move(0);}});
        }
        void move(int offset){
            start=offset;render();update();scroll.scrollTo(0,0);
        }
        void save(){
            actions.save();
            if(filter==Filter.CHOSEN)render();
            update();
        }
        void update(){
            for(Map.Entry<Filter,TextView> entry:filters.entrySet()){
                boolean on=entry.getKey()==filter;
                TextView t=entry.getValue();
                if(entry.getKey()==Filter.CHOSEN)t.setText(host.getString(R.string.sync_chosen_filter,plan.chosen));
                ((View)t.getParent()).setSelected(on);
                t.setTextColor(on?0xffc6dafa:MUTED);
                t.setBackground(surface(on?0x1aa4c4f5:0,99,on?0x44a4c4f5:0x1affffff));
            }
            bulk.setText(plan.edits==0?(plan.allSelected()?R.string.sync_clear_new:R.string.sync_select_new):
                (plan.allSelected()?R.string.sync_clear_edits:R.string.sync_select_edits));
            for(Runnable marker:markers)marker.run();
            chosen.setText(host.getString(R.string.sync_chosen_count,plan.chosen,plan.rows.size()));
            phone.setText(host.getString(R.string.sync_to_phone,plan.phone+plan.removeHere));
            sheets.setText(host.getString(R.string.sync_to_sheets,plan.sheets+plan.removeThere));
            review.setEnabled(plan.chosen>0);review.setAlpha(plan.chosen>0?1:.4f);
            review.setText(plan.chosen==0?host.getString(R.string.sync_choices):host.getString(R.string.sync_choices_count,plan.chosen));
        }
        void render(){
            list.removeAllViews();markers.clear();
            List<Change> visible=plan.filtered(filter);
            while(start>0&&start>=visible.size())start-=PAGE;
            if(visible.isEmpty()){
                TextView empty=txt("No changes here",17,INK,true);
                empty.setGravity(Gravity.CENTER);pad(empty,0,28,0,28);add(list,empty);
            }
            if(filter==Filter.REMOVALS&&plan.safeRemovals>1){
                add(list,button("Select removals without conflicts",13,BLUE,()->{plan.selectRemovals();save();}));
            }
            int end=Math.min(visible.size(),start+PAGE);
            for(int i=start;i<end;){
                Change c=visible.get(i);
                int next=i+1;
                while(next<end&&cardKey(c).equals(cardKey(visible.get(next))))next++;
                LinearLayout card=panel(CARD,15,LINE),header=row(),identity=column();
                pad(header,13,6,13,8);
                add(identity,limit(txt(head(c),22,INK,true),3));
                if(!reading(c).isEmpty()){gap(identity,2);add(identity,limit(txt(reading(c),12,MUTED,false),2));}
                weight(header,identity);gap(header,8);
                boolean linked=plan.linked.contains(c)&&(!c.removal||plan.families.get(c).changes.size()>1);
                boolean mixed=false;
                for(int j=i+1;j<next;j++)if(c.added()!=visible.get(j).added())mixed=true;
                if(linked)header.addView(tag(narrow?"Linked":"Linked meanings",MUTED,"link"));
                else if(!mixed)header.addView(kind(c));
                add(card,header);
                for(int j=i;j<next;j++)sense(card,visible.get(j),linked||mixed);
                add(list,card);gap(list,12);i=next;
            }
            if(visible.size()>PAGE)add(list,pager(start,visible.size(),this::move));
        }
        void sense(LinearLayout card,Change c,boolean showKind){
            rule(card);
            LinearLayout line=row(),open=row(),copy=column(),glossLine=row();
            pad(line,c.removal?16:3,2,9,2);
            Tick tick=c.removal?null:new Tick();
            if(tick!=null){
                tick.setContentDescription((c.added()?"Add ":"Use Sheets for ")+head(c)+" · "+gloss(c));
                tick.setOnClickListener(v->{plan.choose(c,tick.isChecked()?USE:"",null);save();});
                line.addView(tick,dp(48),dp(52));
            }
            String name=gloss(c);
            if(!c.added()&&!c.removal&&!c.phone.optString(2).equals(c.sheet.optString(2)))
                name=c.phone.optString(2)+" → "+(c.sheet.optString(2).isEmpty()?"Remove":name);
            TextView meaning=limit(txt(name,15,INK,true),3);
            if(showKind){
                if(narrow)glossLine.setOrientation(LinearLayout.VERTICAL);
                else meaning.setMaxWidth(dp(config.screenWidthDp-2*side-85-(c.added()?105:58)));
                glossLine.addView(meaning);gap(glossLine,narrow?3:6);glossLine.addView(kind(c));
            }else weight(glossLine,meaning);
            add(copy,glossLine);gap(copy,4);
            String detail=c.removal?c.removalEvent():c.added()?(c.key().endsWith("-1")?"New word":"New meaning"):changed(c);
            add(copy,txt(join(detail,c.where()),11.5f,MUTED,false));gap(copy,2);
            List<String> names=new ArrayList<>();
            for(int j=0;j<Math.min(2,c.fields.length());j++)names.add(field(c.fields.optInt(j)));
            String preview=c.removal?"Review removal details":String.join(" · ",names);
            if(plan.splits.contains(c))preview="Separate entry from "+c.phone.optString(0);
            if(!preview.isEmpty())add(copy,limit(txt(preview,11.5f,DIM,false),2));
            if(!c.error.isEmpty()||c.conflict)add(copy,txt(!c.error.isEmpty()?"Check row":c.removal?"Surviving copy changed":"Both copies changed",12,AMBER,true));
            TextView label=txt("",11,c.removal?AMBER:GREEN,true);pad(label,0,4,0,0);add(copy,label);
            markers.add(()->{
                if(tick!=null)tick.setChecked(plan.selected(c));
                String value=plan.label(c);
                label.setText(value);label.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
            });
            weight(open,copy);gap(open,8);glyph(open,"next",MUTED,17);
            pad(open,1,8,3,8);open.setMinimumHeight(dp(64));
            tap(open,null,9,()->showPage(new Comparison(c)));weight(line,open);add(card,line);
            if(c.removal){
                LinearLayout wrap=column(),note=row(),message=column();pad(wrap,12,0,12,12);
                note.setGravity(Gravity.TOP);pad(note,10,9,10,9);
                glyph(note,"archive",AMBER,17);gap(note,10);
                add(message,txt(c.fromSheet()?"Archive reason":"Missing on phone",12,AMBER,true));gap(message,2);
                String why=c.explanation();int at=EntryExtras.trailingSource(why);
                if(at>0)why=why.substring(0,at).trim();
                add(message,limit(txt(why,12,MUTED,false),2));weight(note,message);
                tap(note,surface(0x0de8bc8f,8,0),8,()->showPage(new Comparison(c)));
                add(wrap,note);add(card,wrap);
            }
        }
    }

    private final class Tick extends CompoundButton {
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Tick(){super(host,null,android.R.attr.checkboxStyle);setButtonDrawable((android.graphics.drawable.Drawable)null);setMinWidth(0);}
        @Override public CharSequence getAccessibilityClassName(){return CheckBox.class.getName();}
        @Override protected void onDraw(Canvas canvas){
            float x=getWidth()/2f,y=getHeight()/2f,r=dp(10);
            pen.setStyle(isChecked()?Paint.Style.FILL:Paint.Style.STROKE);
            pen.setColor(isChecked()?BLUE:0xff8691a0);pen.setStrokeWidth(1.5f*getResources().getDisplayMetrics().density);
            canvas.drawRoundRect(x-r,y-r,x+r,y+r,dp(6),dp(6),pen);
            if(isChecked()){
                pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeWidth(dp(2));pen.setColor(0xff142338);
                canvas.drawLine(x-dp(5),y,x-dp(1),y+dp(4),pen);canvas.drawLine(x-dp(1),y+dp(4),x+dp(6),y-dp(4),pen);
            }
        }
    }
    private void choose(Change c,String choice,JSONObject edits){
        plan.choose(c,choice,edits);
        overview.save();
        showPage(overview);
    }
    private final class Comparison extends Page {
        final Change item;
        final List<Section> fields=new ArrayList<>();
        TextView expand;
        Comparison(Change c){
            super(overview,c.removal?"Review removal":"Compare changes",pair.label());
            item=c;
            LinearLayout hero=row(),identity=column();hero.setGravity(Gravity.TOP);
            add(identity,txt(head(c),28,INK,true));gap(identity,2);
            TextView translation=txt(gloss(c),19,INK,true);translation.setTextIsSelectable(true);
            add(identity,translation);gap(identity,4);
            add(identity,txt(join(reading(c),c.where(),c.removal?"":changed(c)),12,MUTED,false));
            weight(hero,identity);gap(hero,10);hero.addView(kind(c));
            add(content,hero);gap(content,12);
            if(!c.error.isEmpty())notice("info","Check this row.",c.error,true);
            if(c.conflict)notice("info",c.removal?"The surviving copy changed.":"Both copies changed.",
                c.removal?"Review the remaining values before removing anything.":"Compare the fields before choosing.",true);
            LinearLayout bar=row();
            add(footer,bar);gap(footer,9);
            if(c.removal)removal(bar);else changes(bar);
            if(!compact&&config.fontScale<=1.25f){
                TextView hint=txt("Nothing is applied until you confirm.",11,MUTED,false);
                hint.setGravity(Gravity.CENTER);gap(footer,6);add(footer,hint);
            }
        }
        void notice(String icon,String title,String body,boolean warning){
            add(content,info(icon,title,body,warning));gap(content,8);
        }
        void changes(LinearLayout bar){
            Change c=item;
            boolean linked=plan.linked.contains(c);
            if(plan.splits.contains(c))notice("info","Separate entry.",
                "Use Sheets moves this meaning to its own entry with a new Sense ID in Sheets. Other meanings stay with "+c.phone.optString(0)+".",true);
            if(linked){
                List<String> meanings=new ArrayList<>();
                int total=0;
                for(Change other:plan.families.get(c).changes)if(!other.removal){
                    if(total++<2)meanings.add(gloss(other));
                }
                String names=String.join(" and ",meanings);
                String detail=total==2&&names.length()<80?"Your choice applies to both “"+meanings.get(0)+"” and “"+meanings.get(1)+"”.":"Your choice applies to all "+total+" linked meanings.";
                if(!plan.canKeep(c))detail+=" Use Sheets adds the linked meanings together.";
                notice("link","Linked meanings",detail,false);
            }
            if(c.added()&&plan.families.get(c).additions>1)
                notice("link","Dependent meanings.","Adding this includes earlier meanings. Skipping it also skips the ones that follow.",false);
            LinearLayout line=row();
            weight(line,txt((narrow?"Fields":c.added()?"New fields":"Changed fields")+" · "+c.fields.length(),14,INK,true));
            gap(line,8);
            expand=button("Expand all",12,BLUE,()->{
                boolean open=!allOpen();
                for(Section f:fields)f.setOpen(open);
                expandLabel();
            });
            line.addView(expand);add(content,line);
            for(int i=0;i<c.fields.length();i++){
                int col=c.fields.optInt(i);
                String state=c.added()||c.phone.optString(col).isEmpty()?"Added":c.sheet.optString(col).isEmpty()?"Cleared":"Changed";
                fields.add(new Section(field(col),state,box->values(box,col)));
            }
            if(!fields.isEmpty())fields.get(0).setOpen(true);
            expandLabel();
            full("See full Sheets entry",c.sheet);
            if(!c.added())full("See full phone entry",c.phone);
            if(plan.canKeep(c)){
                secondary(bar,c.added()?"Skip":"Keep mine",()->choose(c,c.added()?SKIP:KEEP,null));
                if(plan.canEdit(c))secondary(bar,"Edit",()->showPage(new Editor(this)));
                add(content,note(c.added()?"Skip hides this version until it changes in Sheets. Later keeps it in review.":
                    "Keep mine sends your values to Sheets. Later leaves both copies untouched."));
            }
            secondary(bar,"Later",()->choose(c,LATER,null));
            commit(c.added()?"Add":"Use Sheets",false,()->choose(c,USE,null));
        }
        void removal(LinearLayout bar){
            Change c=item;
            boolean from=c.fromSheet();
            LinearLayout flow=row();flow.setBackground(surface(0,12,LINE));pad(flow,10,12,10,12);
            weight(flow,node(from,from&&c.row>0?"Cleared":"Missing"));
            gap(flow,8);glyph(flow,"next",AMBER,17);gap(flow,8);
            weight(flow,node(!from,"Still present"));add(content,flow);gap(content,12);
            LinearLayout archive=panel(0x0be8bc8f,12,0x29e8bc8f),title=row();
            pad(archive,14,14,14,14);glyph(title,"archive",AMBER,20);gap(title,10);
            weight(title,txt("Why this removal?",14,AMBER,true));add(archive,title);gap(archive,9);
            String reason=c.explanation();
            int at=EntryExtras.trailingSource(reason);
            TextView explanation=txt(at>0?reason.substring(0,at).trim():reason,13,0xffe6ded4,false);
            explanation.setLineSpacing(dp(4),1f);explanation.setTextIsSelectable(true);
            add(archive,explanation);
            if(at>0)host.entrySource(archive,reason.substring(at));
            add(content,archive);gap(content,13);
            notice("info","Choose carefully.",from?
                "Removing the last meaning deletes the entry and its private notes on this phone. Restore in Sheets sends the phone copy back.":
                "Remove from Sheets archives and clears the linked rows together. Restore on phone brings back only the shared fields, without private notes.",true);
            full(from?"See preserved phone entry":"See preserved Sheets entry",surviving(c));
            secondary(bar,c.keepLabel(),()->choose(c,KEEP,null));
            secondary(bar,"Later",()->choose(c,LATER,null));
            commit(c.useLabel(),from,()->choose(c,USE,null));
            if(!from){
                TextView remove=(TextView)bar.getChildAt(0);remove.setTextColor(RED);
                remove.setBackground(new RippleDrawable(ColorStateList.valueOf(LINE),surface(0,11,0x66edb1af),null));
            }
        }
        View node(boolean sheet,String status){
            LinearLayout node=panel(0x07ffffff,8,0);node.setGravity(Gravity.CENTER);
            pad(node,4,10,4,10);glyph(node,sheet?"table-2":"phone",MUTED,20);
            gap(node,4);node.addView(txt(sheet?"Sheets":"Phone",13,INK,true),-2,-2);
            gap(node,6);node.addView(note(status),-2,-2);return node;
        }
        boolean allOpen(){for(Section f:fields)if(!f.open)return false;return true;}
        void expandLabel(){if(expand!=null)expand.setText(allOpen()?"Collapse all":"Expand all");}
        private final class Section {
            final LinearLayout frame,header=row(),box=column();
            final View arrow=icon("next",MUTED);
            final String name;
            final java.util.function.Consumer<LinearLayout> fill;
            boolean open;
            Section(String name,String status,java.util.function.Consumer<LinearLayout> fill){
                this.name=join(name,status);this.fill=fill;
                frame=panel(status.isEmpty()?0:CARD,12,LINE);
                header.setMinimumHeight(dp(48));pad(header,12,6,12,6);
                weight(header,txt(name,13,INK,true));gap(header,9);
                if(!status.isEmpty()){header.addView(tag(status,MUTED,null));gap(header,9);}
                header.addView(arrow,dp(17),dp(17));
                tap(header,null,11,()->{setOpen(!open);expandLabel();});
                add(frame,header);add(frame,box);add(content,frame);gap(content,8);
                setOpen(false);
            }
            void setOpen(boolean show){
                open=show;
                if(show&&box.getChildCount()==0){
                    rule(box);LinearLayout inner=column();pad(inner,12,12,12,12);
                    fill.accept(inner);add(box,inner);
                }
                header.setContentDescription(name+(open?", expanded":", collapsed"));
                box.setVisibility(show?View.VISIBLE:View.GONE);
                if(header.isLaidOut()&&android.animation.ValueAnimator.areAnimatorsEnabled())
                    arrow.animate().rotation(show?90:0).setDuration(135);
                else arrow.setRotation(show?90:0);
            }
        }
        void full(String label,JSONArray data){
            new Section(label,"",box->{
                for(int col=0;col<DictionarySync.FIELDS.length;col++){
                    String value=data.optString(col);
                    if(value.isEmpty())continue;
                    if(box.getChildCount()>0){gap(box,8);rule(box);gap(box,8);}
                    add(box,txt(field(col),11,MUTED,true));gap(box,5);
                    TextView t=txt(value,13,INK,false);t.setTextIsSelectable(true);add(box,t);
                }
            });
        }
        void values(LinearLayout box,int col){
            String a=item.phone.optString(col),b=item.sheet.optString(col);
            ReviewDiff diff=new ReviewDiff(a,b);
            TextView old=item.added()?null:version(box,"On phone","phone",true,a);
            if(old!=null)gap(box,10);
            TextView next=version(box,"In Sheets","table-2",false,b);
            java.util.function.Consumer<Boolean> render=full->{
                if(old!=null)mark(old,diff,true,full);
                mark(next,diff,false,full);
            };
            render.accept(false);
            if(diff.shortened()){
                TextView toggle=button("Show full context",12,BLUE,()->{});
                toggle.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                toggle.setOnClickListener(v->{
                    boolean full=!v.isSelected();v.setSelected(full);render.accept(full);
                    toggle.setText(full?"Show changes only":"Show full context");
                });
                add(box,toggle);
            }
            if(!a.equals(b)&&a.trim().equals(b.trim()))add(box,note("Spacing differs at the beginning or end."));
            if(EDIT.equals(item.choice(plan.draft))){
                JSONObject values=plan.draft.optJSONObject(item.version).optJSONObject("edits");
                String value=values.optString(""+col,b);
                gap(box,10);version(box,"Your edit","pencil",false,value).setText(value.isEmpty()?"Empty":value);
            }
        }
        TextView version(LinearLayout box,String title,String symbol,boolean old,String raw){
            LinearLayout label=row();
            int color=old?0xffd6aaa8:0xffa5d2b7;
            glyph(label,symbol,color,14);gap(label,6);
            TextView name=txt(title.toUpperCase(Locale.ROOT),10,color,true);name.setLetterSpacing(.055f);
            weight(label,name);add(box,label);gap(box,5);
            LinearLayout block=row();block.setBackground(surface(INSET,8,0));
            View edge=new View(host);edge.setBackgroundColor(old?0x70c78d8b:0x798dcaa7);
            block.addView(edge,dp(2),-1);
            TextView value=txt(raw,13,INK,false);
            pad(value,10,10,10,10);value.setTextIsSelectable(true);value.setLineSpacing(dp(2),1f);
            weight(block,value);add(box,block);return value;
        }
        void mark(TextView text,ReviewDiff diff,boolean old,boolean full){
            String mid=old?diff.oldValue:diff.newValue;
            String left=full?diff.left:diff.shortLeft,right=full?diff.right:diff.shortRight;
            boolean empty=mid.isEmpty();
            if(empty&&!full)mid=left.isEmpty()&&right.isEmpty()?"Empty":"∅";
            SpannableString result=new SpannableString(left+mid+right);
            int from=left.length(),to=from+mid.length();
            if(to>from){
                result.setSpan(new BackgroundColorSpan(old?0x20e99285:0x248dd5a8),from,to,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                result.setSpan(new ForegroundColorSpan(old?0xffe9b7b3:0xffb9e9cc),from,to,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if(old&&!empty)result.setSpan(new StrikethroughSpan(),from,to,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            text.setTextColor(0xffa8afbb);text.setText(result);
        }
    }
    private final class Editor extends Page {
        final Map<Integer,EditText> inputs=new LinkedHashMap<>();
        final Change item;
        Editor(Comparison comparison){
            super(comparison,"Edit changes",join(head(comparison.item),gloss(comparison.item)));
            item=comparison.item;
            add(content,info("pencil","","Edit only the changed fields. Your final values may go to both phone and Sheets.",false));
            gap(content,4);
            JSONObject saved=plan.draft.optJSONObject(item.version),values=saved==null?null:saved.optJSONObject("edits");
            for(int i=0;i<item.fields.length();i++){
                int col=item.fields.optInt(i);
                String value=item.sheet.optString(col);
                if(values!=null)value=values.optString(""+col,value);
                TextView label=txt(field(col),12,MUTED,false);
                gap(content,12);add(content,label);gap(content,5);
                EditText input=new EditText(host);
                input.setId(View.generateViewId());label.setLabelFor(input.getId());
                input.setBackground(surface(0xff191c21,9,0x24ffffff));
                input.setOnFocusChangeListener((v,focus)->v.setBackground(surface(0xff191c21,9,focus?BLUE:0x24ffffff)));
                input.setGravity(Gravity.TOP|Gravity.START);input.setTextSize(13);input.setTextColor(INK);
                input.setTypeface(host.type().ui(value,false));input.setLineSpacing(dp(2),1f);
                input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
                input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
                input.setMinHeight(dp(80));input.setMaxLines(6);pad(input,10,10,10,10);
                input.setText(value);inputs.put(col,input);add(content,input);
            }
            commit("Save choice",false,this::save);
        }
        void save(){
            JSONObject edits=new JSONObject();
            try{
                for(Map.Entry<Integer,EditText> e:inputs.entrySet()){
                    String value=e.getValue().getText().toString().trim();
                    if((e.getKey()==0||e.getKey()==2)&&value.isEmpty()){
                        e.getValue().requestFocus();e.getValue().setError("Enter a value");return;
                    }
                    edits.put(""+e.getKey(),value);
                }
                choose(item,EDIT,edits);
            }catch(JSONException e){Toast.makeText(host,"Could not save this choice",Toast.LENGTH_SHORT).show();}
        }
    }
    private final class Confirmation extends Page {
        final List<Change> choices=plan.filtered(Filter.CHOSEN);
        final LinearLayout chosen=column();
        Confirmation(){
            super(overview,"Apply your choices?","Final review · no changes yet");
            TextView title=txt("SYNC SUMMARY",10,MUTED,true);title.setLetterSpacing(.11f);add(content,title);
            gap(content,6);add(content,txt("Here’s what will happen.",23,INK,true));gap(content,15);
            summary("phone","Update on phone","Use the reviewed values",plan.phone,false);
            summary("table-2","Send to Sheets","Write the reviewed values",plan.sheets,false);
            summary("archive","Remove from phone","Remove the selected meanings",plan.removeHere,true);
            summary("archive","Remove from Sheets","Archive and clear the linked rows",plan.removeThere,true);
            summary("clock","Review later","Leave both copies untouched",plan.later,false);
            summary("clock","Skip","Hide this version until it changes",plan.skipped,false);
            gap(content,8);add(content,txt("Chosen meanings",14,INK,true));gap(content,7);
            add(content,chosen);page(0);
            if(plan.removeHere>0)
                warning("Removing the last meaning deletes its entry and private notes from this phone.");
            if(plan.removeThere>0)
                warning("The selected rows will be archived and cleared in Sheets. Their IDs stay reserved.");
            gap(content,10);
            add(content,note("Only matching versions will be applied. Unchosen changes remain available. Routine sync continues separately."+
                (plan.phone+plan.removeHere>0?" This replaces the previous spreadsheet undo. Remove new words individually.":"")));
            boolean danger=plan.removeHere+plan.removeThere>0;
            commit(danger?"Confirm removals & changes":"Confirm choices",danger,()->{
                if(!submitting&&actions.ready()){
                    submitting=true;actions.confirm();
                }
            });
            TextView back=button("Back to review",13,BLUE,()->showPage(overview));
            back.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(footer,back);
        }
        void warning(String description){
            gap(content,12);add(content,info("info","Removal confirmation",description,true));gap(content,6);
        }
        void summary(String symbol,String name,String detail,int count,boolean warning){
            if(count==0)return;
            LinearLayout line=row(),copy=column();
            line.setBackground(surface(PANEL,12,LINE));pad(line,12,12,12,12);
            glyph(line,symbol,warning?AMBER:BLUE,22);gap(line,12);
            add(copy,txt(name,14,INK,true));gap(copy,3);add(copy,txt(detail,12,MUTED,false));
            weight(line,copy);gap(line,8);line.addView(txt(""+count,21,warning?AMBER:INK,true));
            add(content,line);gap(content,8);
        }
        void page(int start){
            chosen.removeAllViews();
            for(int i=start;i<Math.min(start+PAGE,choices.size());i++){
                Change c=choices.get(i);
                LinearLayout line=narrow?column():row();pad(line,0,8,0,8);
                String meaning=join(head(c),gloss(c));
                if(KEEP.equals(c.choice(plan.draft))&&!c.removal)
                    meaning=join(c.phone.optString(0),EntryText.gloss(c.phone.optString(2),c.phone.optString(18)));
                if(EDIT.equals(c.choice(plan.draft))){
                    JSONObject values=plan.draft.optJSONObject(c.version).optJSONObject("edits");
                    meaning=join(values.optString("0",c.phone.optString(0)),EntryText.gloss(
                        values.optString("2",c.phone.optString(2)),values.optString("18",c.phone.optString(18))));
                }
                TextView word=txt(meaning,13,INK,false),decision=txt(plan.label(c),13,c.removal?AMBER:BLUE,false);
                if(narrow){add(line,word);gap(line,3);add(line,decision);}
                else{weight(line,word);gap(line,10);decision.setMaxWidth(dp(146));line.addView(decision);}
                add(chosen,line);
                if(c.deletes(plan.draft)){
                    if(choices.size()<=PAGE){
                        add(chosen,note(join(c.removalEvent(),c.explanation())));gap(chosen,8);
                    }else add(chosen,limit(note(join(c.removalEvent(),c.explanation())),3));
                }
                if(plan.selected(c)&&plan.splits.contains(c)){
                    add(chosen,note("Move this meaning to its own entry with a new Sense ID in Sheets. The other meanings stay with "+c.phone.optString(0)+"."));gap(chosen,8);
                }
                rule(chosen);
            }
            if(choices.size()>PAGE)add(chosen,pager(start,choices.size(),offset->{
                page(offset);scroll.post(()->scroll.scrollTo(0,chosen.getTop()));
            }));
        }
    }
}
