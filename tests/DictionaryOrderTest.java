package org.lingua.reader;

import java.util.*;

public class DictionaryOrderTest {
    public static void main(String[] args){
        List<String> ids=Arrays.asList("th:en","fr:en","pi:en","si:en","th:fr");
        DictionaryOrder order=new DictionaryOrder("",Collections.emptySet());
        assert order.reconcile(ids);
        assert order.hidden().equals(new HashSet<>(ids.subList(3,5)));
        order.move("th:en","pi:en");
        assert order.position("th:en")==2;
        order.hide("pi:en",true);
        order.move("th:en","fr:en");
        assert order.position("th:en")==0;
        String saved=order.saved();
        DictionaryOrder restart=new DictionaryOrder(saved,order.hidden());
        assert !restart.reconcile(Arrays.asList("fr:en","th:en","th:fr","si:en"));
        assert restart.saved().equals(saved);
        restart.move("pi:en","fr:en");
        assert restart.saved().equals(saved);
        restart.hide("pi:en",false);
        assert restart.position("pi:en")==2;
        assert restart.reconcile(Arrays.asList("si:en","pi:en","fr:en","th:en","ar:en"));
        assert restart.hidden("ar:en")&&restart.saved().equals(saved+"\nar:en");
        for(String id:restart.hidden())restart.hide(id,false);
        assert restart.hidden().isEmpty();
        for(String id:ids)restart.hide(id,true);
        assert !restart.reconcile(ids);
        assert restart.hidden().size()==5;
    }
}
