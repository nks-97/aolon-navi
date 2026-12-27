package com.nks.aolonnavi;
public class NavTextTest {
    static int n;
    static void eq(String want,String actual){n++;if(!want.equals(actual))throw new AssertionError("expected "+want+" got "+actual);}
    public static void main(String[] args){
        eq("Turn right in 200 m",NavText.extract(true,null,"Turn right in 200 m","Turn right in 200 m"));
        eq("500 m — Keep left",NavText.extract(true,"navigation","500 m","Keep left"));
        eq("",NavText.extract(false,"social","Turn left in 100m"));
        eq("",NavText.extract(true,null,"Google Maps","Searching for GPS"));
        eq("",NavText.extract(true,null,"Navigation ended"));
        eq("Continue on EDSA",NavText.extract(false,"navigation","Continue on EDSA"));
        eq("AB503AV001161",NavText.firmware(new byte[]{(byte)0xA1,0x41,0x42,0x35,0x30,0x33,0x41,0x56,0x30,0x30,0x31,0x31,0x36,0x31}));
        eq("",NavText.firmware(new byte[]{0x26,0x01}));
        eq("",NavText.firmware(new byte[]{(byte)0xa1,0x01}));
        eq("A1 00 FF",NavText.hex(new byte[]{(byte)0xa1,0,(byte)0xff}));
        System.out.println("PASS: "+n+" parser/codec checks");
    }
}
