package org.lingua.reader;

import java.util.*;
import org.json.*;

/** Read-only evidence. A note can explain a detected removal, never initiate one. */
final class RemovalReasons {
    interface Source { RemovalReasons load() throws Exception; }
    private static final String MARKER="Removal reason: ";
    private static final int[] COLUMNS={0,2,18,36,37};
    private final Map<String,String[]> records=new HashMap<>();
    private final Set<String> ambiguous=new HashSet<>();
    private final boolean unavailable;

    private RemovalReasons(boolean unavailable){this.unavailable=unavailable;}
    static RemovalReasons unavailable(){return new RemovalReasons(true);}

    // GridData is sparse. Join by physical location, never by response order.
    static RemovalReasons read(JSONObject response)throws JSONException{
        JSONArray ranges=response.getJSONArray("sheets").getJSONObject(0).getJSONArray("data");
        Map<Integer,String[]> rows=new HashMap<>();
        Set<Integer> seen=new HashSet<>();
        for(int i=0;i<ranges.length();i++){
            JSONObject range=ranges.getJSONObject(i);
            int col=range.optInt("startColumn"),start=range.getInt("startRow");
            int field=Arrays.binarySearch(COLUMNS,col);
            if(field<0||!seen.add(col)||start!=1)return unavailable();
            JSONArray values=range.optJSONArray("rowData");
            if(values==null)continue;
            for(int j=0;j<values.length();j++){
                JSONArray cells=values.getJSONObject(j).optJSONArray("values");
                if(cells==null||cells.length()==0)continue;
                JSONObject cell=cells.getJSONObject(0),value=cell.optJSONObject("userEnteredValue");
                if(value==null)continue;
                String[] row=rows.computeIfAbsent(start+j,k->new String[]{"","","","","",""});
                row[field]=value.has("stringValue")?value.getString("stringValue"):null;
                if(col==37)row[5]=cell.optString("note");
            }
        }
        if(seen.size()!=COLUMNS.length)return unavailable();
        RemovalReasons result=new RemovalReasons(false);
        for(String[] row:rows.values()){
            String id=row[4];
            if(id!=null&&!id.isEmpty()&&result.records.put(id,row)!=null)result.ambiguous.add(id);
        }
        return result;
    }
    String explanation(JSONArray phone){
        if(unavailable)return "The archive could not be checked for a removal reason.";
        String id=phone.optString(37);
        String[] row=records.get(id);
        if(row==null)return "No matching removal reason was found in the archive.";
        String uncertain="The archive could not be matched to a single meaning and reason.";
        if(ambiguous.contains(id))return uncertain;
        for(int i=0;i<COLUMNS.length;i++)if(!phone.optString(COLUMNS[i]).equals(row[i]))return uncertain;
        String reason=null;
        for(String line:row[5].split("[\\r\\n]+")){
            if(!line.startsWith(MARKER))continue;
            if(reason!=null)return uncertain;
            reason=line.substring(MARKER.length()).trim();
        }
        if(reason==null||reason.isEmpty())return "No reason was recorded for this archived meaning.";
        if(reason.length()>1000)return "The removal note is too long. Check the archived Sense ID in Sheets.";
        return "Archive note · "+reason;
    }
}
