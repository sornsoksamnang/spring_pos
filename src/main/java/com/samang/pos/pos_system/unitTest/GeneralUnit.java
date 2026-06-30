package com.samang.pos.pos_system.unitTest;

import java.util.List;

public class GeneralUnit {

    //convert list of string to list of int
    //["dara","samnang"] => [4,7]
    public static List<Integer> toIntegerList(List<String> list){
        return list.stream()
                .map(s -> s.length())
                .toList();
    }

    public static List<Integer> getEvenNumber(List<Integer> list){
        return list.stream()
                .filter(x -> x%2 == 0)
                .toList();
    }
}
