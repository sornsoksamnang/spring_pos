package com.samang.pos.pos_system.unitTest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GeneralUnitTest {
    @Test
    public void testToIntegerList(){
        //Given
        List<String>  name = List.of("Dara","Samnang");

        //When
        List<Integer> list = GeneralUnit.toIntegerList(name);

        //Then
        assertEquals(2, list.size());
        assertEquals(4, list.get(0));
        assertEquals(7, list.get(1));
    }

    @Test
    public void getEvenNumber(){
        //given
        List<Integer> list = List.of(2,4,6,8,10);
        //when
        List<Integer> evenNumber = GeneralUnit.getEvenNumber(list);
        //then
        assertEquals(5, evenNumber.size());  // 2,4,6,8,10 = 5 even numbers
        assertEquals(List.of(2,4,6,8,10), evenNumber);  // verify actual values
    }


}
