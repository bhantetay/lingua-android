package org.lingua.reader;

import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Private review cache. A decision is valid for one exact pair of versions in one workbook. */
final class ReviewQueue {
    static final int LAST=DictionarySync.HEADER.length-1;
    static final String USE="use",KEEP="keep",EDIT="edit",SKIP="skip",LATER="later";
    static final class Change {
        final String version,reason;
        final JSONArray phone,sheet,fields;
        final boolean conflict;
        final boolean removal;
        final int row;
        String error="";
        Change(String workbook,String scope,JSONArray phone,JSONArray sheet,JSONArray fields,boolean conflict)throws Exception{
            this(workbook,scope,phone,sheet,fields,conflict,0,false,"");
        }
        Change(String workbook,String scope,JSONArray phone,JSONArray sheet,JSONArray fields,boolean conflict,
               int row,boolean removal,String context)throws Exception{
            this(workbook,scope,phone,sheet,fields,conflict,row,removal,context,"");
        }
        Change(String workbook,String scope,JSONArray phone,JSONArray sheet,JSONArray fields,boolean conflict,
               int row,boolean removal,String context,String reason)throws Exception{
            this.row=row;this.removal=removal;this.reason=reason;
            this.phone=phone;this.sheet=sheet;this.fields=fields;this.conflict=conflict;
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            for(String str:new String[]{workbook,scope,phone.toString(),sheet.toString(),fields.toString()}){
                hash.update(str.getBytes(StandardCharsets.UTF_8));hash.update((byte)0);
            }
            // Old blanket approvals of blank fields must never authorise a deletion.
            if(removal)hash.update(("removal:"+context).getBytes(StandardCharsets.UTF_8));
            if(removal&&!reason.isEmpty()){
                hash.update((byte)0);
                hash.update(((row>0?"cleared:":"missing:")+reason).getBytes(StandardCharsets.UTF_8));
            }
            version=Base64.getUrlEncoder().withoutPadding().encodeToString(hash.digest());
        }
        private Change(JSONObject data)throws JSONException{
            reason=data.optString("reason");row=data.optInt("row");removal=data.optBoolean("removal");
            phone=data.getJSONArray("p");sheet=data.getJSONArray("s");fields=data.getJSONArray("f");
            version=data.getString("v");conflict=data.optBoolean("conflict");error=data.optString("error");
        }
        JSONObject json()throws JSONException{
            return new JSONObject().put("p",phone).put("s",sheet).put("f",fields).put("v",version)
                .put("conflict",conflict).put("error",error).put("row",row).put("removal",removal).put("reason",reason);
        }
        boolean added(){return phone.length()==0;}
        String key(){return sheet.optString(LAST);}
        String group(){return key().split("-")[0];}
        boolean fromSheet(){return removal&&SheetSlots.cleared(sheet);}
        String word(){return fromSheet()?phone.optString(0):sheet.optString(0);}
        String where(){return row>0?"Row "+row:key();}
        String removalGloss(){
            JSONArray kept=fromSheet()?phone:sheet;
            return EntryText.gloss(kept.optString(2),kept.optString(18));
        }
        String removalEvent(){
            if(!fromSheet())return "Missing on phone";
            return row>0?"Cleared in Sheets":"Sense ID missing from Sheets";
        }
        String explanation(){
            if(!fromSheet())return "No reason was recorded on this phone.";
            return reason.isEmpty()?"No reason is saved in this review. Sync again to check the archive.":reason;
        }
        boolean deletes(JSONObject draft){return removal&&(fromSheet()?USE:KEEP).equals(choice(draft));}
        String useLabel(){return fromSheet()?"Remove from phone":"Restore on phone";}
        String keepLabel(){return fromSheet()?"Restore in Sheets":"Remove from Sheets";}
        boolean sensitive(){
            if(removal||added()||conflict)return true;
            for(int i=0;i<fields.length();i++){
                int c=fields.optInt(i);
                if(c==0||c==2||c==17||c==18||sheet.optString(c).trim().isEmpty())return true;
            }
            return false;
        }
        String choice(JSONObject draft){return draft.optJSONObject(version)==null?"":draft.optJSONObject(version).optString("choice");}
        void decide(JSONObject draft,String value,JSONObject edits){
            try{
                if(value.isEmpty())draft.remove(version);
                else draft.put(version,new JSONObject().put("choice",value).put("edits",edits));
            }catch(JSONException e){throw new IllegalArgumentException(e);}
        }
        // Only cells visible in the comparison may be edited.
        JSONArray target(JSONObject draft)throws JSONException{
            JSONArray result=new JSONArray((added()?sheet:phone).toString());
            JSONObject values=EDIT.equals(choice(draft))?draft.getJSONObject(version).getJSONObject("edits"):new JSONObject();
            for(int i=0;i<fields.length();i++){
                int c=fields.getInt(i);
                result.put(c,values.has(""+c)?values.getString(""+c):sheet.get(c));
            }
            return result;
        }
    }
    final List<Change> changes=new ArrayList<>();
    final Set<String> words=new LinkedHashSet<>();
    int additions;
    void add(Change c){changes.add(c);words.add(c.word());if(c.added())additions++;}
    String encode(String book,String scope)throws JSONException{
        JSONArray rows=new JSONArray();
        for(Change item:changes)rows.put(item.json());
        return new JSONObject().put("book",book).put("scope",scope).put("rows",rows).toString();
    }
    static ReviewQueue read(String source,String book,String scope)throws JSONException{
        ReviewQueue result=new ReviewQueue();
        if(source.isEmpty())return result;
        JSONObject data=new JSONObject(source);
        if(!book.equals(data.optString("book"))||!scope.equals(data.optString("scope")))return result;
        JSONArray rows=data.getJSONArray("rows");
        for(int i=0;i<rows.length();i++)result.add(new Change(rows.getJSONObject(i)));
        // Earlier reviews assumed a single history and bibliography for all meanings.
        for(Change c:result.changes)if(c.error.startsWith("The meanings disagree on "))
            for(int col=14;col<=22;col++)if(DictionarySync.evidence(col)&&
                    c.error.startsWith("The meanings disagree on "+DictionarySync.HEADER[col]+"."))c.error="";
        return result;
    }
    JSONObject retain(JSONObject draft)throws JSONException{
        JSONObject valid=new JSONObject();
        for(Change item:changes)if(draft.has(item.version))valid.put(item.version,draft.getJSONObject(item.version));
        return valid;
    }
    static boolean separate(Change item){
        return !item.removal&&!item.added()&&!item.key().endsWith("-1")&&!item.word().isEmpty()
            &&!item.phone.optString(0).equals(item.word());
    }
    boolean splits(Change item){
        if(!separate(item))return false;
        for(Change other:changes)if(other.group().equals(item.group())&&other.key().endsWith("-1"))
            return !other.word().equals(item.word());
        return true;
    }
    boolean linked(Change item){
        if(item.removal)return !item.fromSheet();
        int size=0;boolean shared=false;
        for(Change c:changes)if(!c.removal&&c.group().equals(item.group())){
            size++;
            if(!c.added())for(int i=0;i<c.fields.length();i++){
                int col=c.fields.optInt(i);
                if(DictionarySync.shared(col)&&(col!=1||c.key().endsWith("-1")))shared=true;
            }
        }
        return size>1&&shared;
    }
    boolean onlyExisting(Change item){
        for(Change c:changes)if(c.group().equals(item.group())&&c.added())return false;
        return true;
    }
    // A shared field and dependent senses must never be resolved differently.
    void choose(Change item,JSONObject draft,String value,JSONObject edits){
        item.decide(draft,value,edits);
        boolean linked=linked(item);
        for(Change other:changes){
            if(other==item||other.removal!=item.removal||!other.group().equals(item.group()))continue;
            if(linked)other.decide(draft,value,null);
            else if(item.added()&&other.added()){
                int here=Integer.parseInt(item.key().split("-")[1]),there=Integer.parseInt(other.key().split("-")[1]);
                if((there<here&&(USE.equals(value)||EDIT.equals(value)))&&!EDIT.equals(other.choice(draft)))other.decide(draft,USE,null);
                if(there>here&&!USE.equals(value)&&!EDIT.equals(value))other.decide(draft,value,null);
            }
        }
    }
}
