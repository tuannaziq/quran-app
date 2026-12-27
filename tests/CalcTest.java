package com.tuannaziq.quran;

/** Prayer calculation and Qibla against reference values made with the adhan 4 library. Run by tests/run.sh. */
public class CalcTest {
    public static void main(String[] a) throws Exception {
        int n = 0, bad = 0;
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[0]))) {
            String[] p = l.split(",");
            double lat = Double.parseDouble(p[4]), lng = Double.parseDouble(p[5]);
            int[] t = Calc.times(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), lat, lng, Double.parseDouble(p[6]), Calc.method(p[0], false), false);
            for (int k = 0; k < 6; k++, n++) if (Math.abs(Math.floorMod(t[k] - Integer.parseInt(p[7 + k]) + 720, 1440) - 720) > 1) { bad++; System.out.println("off by more than 1 minute: " + l + " prayer " + k + " got " + t[k]); }
            if (Math.abs(Calc.qibla(lat, lng) - Double.parseDouble(p[13])) > 0.1) { bad++; System.out.println("qibla " + l); }
        }
        System.out.println(n + " times checked, " + bad + " problems");
        System.exit(bad == 0 && n > 2000 ? 0 : 1);
    }
}
