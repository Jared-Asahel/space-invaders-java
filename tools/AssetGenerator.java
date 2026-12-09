import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Generador de recursos de SPACE INVADERS CU2 (sprites pixel-art PNG y audio WAV sintetizado).
 * Todo es original del proyecto: no hay contenido con derechos de autor ni descargas.
 * Uso: java tools/AssetGenerator.java resources
 *
 * Sprites: se describen como mapas de caracteres ('X' color base, 'A' acento, 'W' blanco, 'L' luz, 'D' sombra,
 * '.' vacío) y se sombrean automáticamente: borde superior iluminado, borde inferior oscuro, ojos (huecos
 * cerrados) oscuros. Escala entera 3x, sin suavizado, para mantener el estilo pixel art.
 */
public class AssetGenerator {
    static final int SCALE = 3;
    static final float SR = 22050f;
    static Path imgDir, sndDir;

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : "resources");
        imgDir = root.resolve("images"); sndDir = root.resolve("sounds");
        Files.createDirectories(imgDir); Files.createDirectories(sndDir);
        sprites();
        sprites3();
        sounds();
        sounds3();
        System.out.println("Recursos generados en " + root.toAbsolutePath());
    }

    // ================================================================== SPRITES
    static final String[] SHIP1 = {   // caza flecha (jugador 1)
        ".......X.......",
        "......XLX......",
        "......XAX......",
        ".....XXAXX.....",
        "..X..XXXXX..X..",
        ".XXX.XXXXX.XXX.",
        "XXXXXXXXXXXXXXX",
        "XXXXXXXXXXXXXXX",
        "XX.XXX...XXX.XX",
        "X...X.....X...X"};
    static final String[] SHIP2 = {   // nave ancha de cañones gemelos (jugador 2)
        "......XXX......",
        ".....XXAXX.....",
        ".....XXAXX.....",
        "..X..XXXXX..X..",
        "..X.XXXXXXX.X..",
        ".XXXXXXXXXXXXX.",
        "XXXXXXXXXXXXXXX",
        "XXX.XXXXXXX.XXX",
        "XX...XX.XX...XX",
        "X.....X.X.....X"};
    static final String[] SQUID1 = {"...XX...","..XXXX..",".XXXXXX.","XX.XX.XX","XXXXXXXX","..X..X..",".X.XX.X.","X.X..X.X"};
    static final String[] SQUID2 = {"...XX...","..XXXX..",".XXXXXX.","XX.XX.XX","XXXXXXXX",".X.XX.X.","X......X",".X....X."};
    static final String[] CRAB1 = {"..X.....X..","...X...X...","..XXXXXXX..",".XX.XXX.XX.","XXXXXXXXXXX","X.XXXXXXX.X","X.X.....X.X","...XX.XX..."};
    static final String[] CRAB2 = {"..X.....X..","X..X...X..X","X.XXXXXXX.X","XXX.XXX.XXX","XXXXXXXXXXX",".XXXXXXXXX.","..X.....X..",".X.......X."};
    static final String[] OCTO1 = {"....XXXX....",".XXXXXXXXXX.","XXXXXXXXXXXX","XXX..XX..XXX","XXXXXXXXXXXX","...XX..XX...","..XX.XX.XX..","XX........XX"};
    static final String[] OCTO2 = {"....XXXX....",".XXXXXXXXXX.","XXXXXXXXXXXX","XXX..XX..XXX","XXXXXXXXXXXX","..XXX..XXX..",".XX..XX..XX.","..XX....XX.."};
    static final String[] ARM1 = {".XXXXXXXXX.","XXXXXXXXXXX","XWW.XXX.WWX","XW..XXX..WX","XXXXXXXXXXX",".XXX...XXX.",".X.XXXXX.X.","X.X.....X.X"};
    static final String[] ARM2 = {".XXXXXXXXX.","XXXXXXXXXXX","XWW.XXX.WWX","XW..XXX..WX","XXXXXXXXXXX",".XXX...XXX.","..XXXXXXX..",".X.X...X.X."};
    static final String[] UFO = {".....XXXXXX.....","...XXXXXXXXXX...","..XXXXXXXXXXXX..",".XXAXXAXXAXXAXX.","XXXXXXXXXXXXXXXX","..XXX..XX..XXX..","...X........X..."};

    // iconos de bonus (9x9) dentro de una cápsula de 11x11
    static final String[] IC_SHIELD = {"XXXXXXXXX","XLLXXXXXX","XLXXXXXXX","XXXXXXXXX","XXXXXXXXX",".XXXXXXX.","..XXXXX..","...XXX...","....X...."};
    static final String[] IC_RAPID  = {"......XX.",".....XX..","....XX...","...XXXXX.",".....XX..","....XX...","...XX....","..XX.....",".X......."};
    static final String[] IC_TRIPLE = {"..X.X.X..","..X.X.X..","...XXX...","...XXX...","....X....","....X....","....X....","...XXX...","..XXXXX.."};
    static final String[] IC_LIFE   = {".XX...XX.","XXLX.XXXX","XXXXXXXXX","XXXXXXXXX",".XXXXXXX.","..XXXXX..","...XXX...","....X....","........."};
    static final String[] IC_BOMB   = {"......X.X",".....XX..","...XXXX..","..XXXXXX.",".XXLXXXXX",".XLXXXXXX",".XXXXXXXX","..XXXXXX.","...XXXX.."};

    static void sprites() throws IOException {
        sprite("player1.png", SHIP1, 0x2BD9FF, 0xFFE14D);
        sprite("player2.png", SHIP2, 0xFF4FD8, 0xFFB02E);
        sprite("squid_1.png", SQUID1, 0x37E8FF, 0);   sprite("squid_2.png", SQUID2, 0x37E8FF, 0);
        sprite("crab_1.png", CRAB1, 0xFFD93D, 0);     sprite("crab_2.png", CRAB2, 0xFFD93D, 0);
        sprite("octopus_1.png", OCTO1, 0xFF4FD8, 0);  sprite("octopus_2.png", OCTO2, 0xFF4FD8, 0);
        sprite("armored_1.png", ARM1, 0x9B5CFF, 0);   sprite("armored_2.png", ARM2, 0x9B5CFF, 0);
        sprite("armored_damaged_1.png", ARM1, 0xFF8A2B, 0); sprite("armored_damaged_2.png", ARM2, 0xFF8A2B, 0);
        sprite("ufo.png", UFO, 0xFF4F6D, 0xFFE14D);
        capsule("pu_shield.png", IC_SHIELD, 0x37E8FF);
        capsule("pu_rapid.png", IC_RAPID, 0xFFD93D);
        capsule("pu_triple.png", IC_TRIPLE, 0xFF4FD8);
        capsule("pu_life.png", IC_LIFE, 0xFF5C7A);
        capsule("pu_bomb.png", IC_BOMB, 0xFF8A2B);
        // Icono de la aplicación
        BufferedImage icon = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = icon.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(0x0B0B2B), 0, 128, new Color(0x3A0B6D)));
        g.fillRoundRect(0, 0, 128, 128, 28, 28);
        g.setColor(Color.WHITE);
        Random r = new Random(7);
        for (int i = 0; i < 30; i++) g.fillRect(r.nextInt(124), r.nextInt(124), 2, 2);
        BufferedImage ship = shaded(SHIP1, 0x2BD9FF, 0xFFE14D, 7);
        g.drawImage(ship, 11, 30, null);
        g.dispose();
        ImageIO.write(icon, "png", imgDir.resolve("icon.png").toFile());
    }


    // ---- fase 3: jefes, dron e iconos de poderes (mapas generados con simetría; ver sprites3())
    static final String[] BOSS_DESTROYER_1 = {
        "........................XX........................",
        "........................XX........................",
        "........................XX........................",
        "..................XXXXXXXXXXXXXX..................",
        ".................XXXXXXXXXXXXXXXX.................",
        "................XXXXXX......XXXXXX................",
        "...............XXXXXXX......XXXXXXX...............",
        "..............XXXXXXDDDDDDDDDDXXXXXX..............",
        "...XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX...",
        "...XXXXXXXXXAAXXXXXXXXXXXXXXXXXXXXXXAAXXXXXXXXX...",
        "XXXXXXAAXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXAAXXXXXX",
        "XXXXXXDDXXDDXXDDXXDDXXXXXXXXXXDDXXDDXXDDXXDDXXXXXX",
        "..XXXXDDXXDDXXDDXXDDXXXXXXXXXXDDXXDDXXDDXXDDXXXX..",
        "....XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX....",
        "......XXXXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXXXX......",
        "........XXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXX........",
        "..........XXXXXXXXXXXXDDDDDDXXXXXXXXXXXX..........",
        "...........DDDD...DDD.DAAAAD.DDD...DDDD...........",
        "...........DDDD...DDD..AAAA..DDD...DDDD...........",
        "...........DAAD...AAA........AAA...DAAD..........."};
    static final String[] BOSS_DESTROYER_2 = {
        "........................XX........................",
        "........................XX........................",
        "........................XX........................",
        "..................XXXXXXXXXXXXXX..................",
        ".................XXXXXXXXXXXXXXXX.................",
        "................XXXXXX......XXXXXX................",
        "...............XXXXXXX......XXXXXXX...............",
        "..............XXXXXXDDDDDDDDDDXXXXXX..............",
        "...XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX...",
        "...XXXXXXXXXAAXXXXXXXXXXXXXXXXXXXXXXAAXXXXXXXXX...",
        "XXXXXXAAXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXAAXXXXXX",
        "XXXXXXDDXXDDXXDDXXDDXXXXXXXXXXDDXXDDXXDDXXDDXXXXXX",
        "..XXXXDDXXDDXXDDXXDDXXXXXXXXXXDDXXDDXXDDXXDDXXXX..",
        "....XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX....",
        "......XXXXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXXXX......",
        "........XXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXX........",
        "..........XXXXXXXXXXXXDDDDDDXXXXXXXXXXXX..........",
        "...........DDDD...DDD.DWWWWD.DDD...DDDD...........",
        "...........DDDD...DDD..WWWW..DDD...DDDD...........",
        "...........DWWD...WWW........WWW...DWWD..........."};
    static final String[] BOSS_CARRIER_1 = {
        "......................XXXXXXXXXXXX......................",
        "......................XXXXXXXXXXXX......................",
        ".....................XXX........XXX.....................",
        ".....................XXX........XXX.....................",
        "....................XXXXXXXXXXXXXXXX....................",
        "..................DDXXXXXXXXXXXXXXXXDD..................",
        "...XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX...",
        "..XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX..",
        "XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX",
        "XXXXXWXXAXXWXXAXXWXXAXXWXXXXXXXXWXXAXXWXXAXXWXXAXXWXXXXX",
        "DDXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXDD",
        "DDXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXDD",
        "XXXDDDDDDDDDDDDDDDDDDDDDDXXXXXXDDDDDDDDDDDDDDDDDDDDDDXXX",
        "XXXXXXXXXXXXXXXXDDDDDDDDDDDDDDDDDDDDDDDDXXXXXXXXXXXXXXXX",
        "..XXXXXXXXXXXXXXDD....................DDXXXXXXXXXXXXXX..",
        ".....XXXXXXXXXXXDD....................DDXXXXXXXXXXX.....",
        "....XXXX..XXXXXXDD....................DDXXXXXX..XXXX....",
        "....XXXX..XXAAAXDDDDDDDDDDDDDDDDDDDDDDDDXAAAXX..XXXX....",
        "....XXXX..XXAAAX........................XAAAXX..XXXX....",
        "....XAAX....XXXX........................XXXX....XAAX....",
        ".....AA.....XXXX........................XXXX.....AA....."};
    static final String[] BOSS_CARRIER_2 = {
        "......................XXXXXXXXXXXX......................",
        "......................XXXXXXXXXXXX......................",
        ".....................XXX........XXX.....................",
        ".....................XXX........XXX.....................",
        "....................XXXXXXXXXXXXXXXX....................",
        "..................DDXXXXXXXXXXXXXXXXDD..................",
        "...XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX...",
        "..XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX..",
        "XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX",
        "XXXXXAXXWXXAXXWXXAXXWXXAXXXXXXXXAXXWXXAXXWXXAXXWXXAXXXXX",
        "DDXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXDD",
        "DDXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXDD",
        "XXXDDDDDDDDDDDDDDDDDDDDDDXXXXXXDDDDDDDDDDDDDDDDDDDDDDXXX",
        "XXXXXXXXXXXXXXXXDDDDDDDDDDDDDDDDDDDDDDDDXXXXXXXXXXXXXXXX",
        "..XXXXXXXXXXXXXXDD....................DDXXXXXXXXXXXXXX..",
        ".....XXXXXXXXXXXDD....................DDXXXXXXXXXXX.....",
        "....XXXX..XXXXXXDD....................DDXXXXXX..XXXX....",
        "....XXXX..XXWWWXDDDDDDDDDDDDDDDDDDDDDDDDXWWWXX..XXXX....",
        "....XXXX..XXWWWX........................XWWWXX..XXXX....",
        "....XWWX....XXXX........................XXXX....XWWX....",
        ".....WW.....XXXX........................XXXX.....WW....."};
    static final String[] BOSS_CORE_1 = {
        ".................X.................",
        "................XXX................",
        "..............XXXXXXX..............",
        "...........XXXXXXXXXXXXX...........",
        "..........XXAXXXXXXXXXAXX..........",
        "........XXXXXXX.XXX.XXXXXXX........",
        ".......XXXXX....XXX....XXXXX.......",
        ".......XXXX..XXXXXXXXX..XXXX.......",
        "......XXXX..XXXXDDDXXXX..XXXX......",
        ".....XXXX..XXXDDDDDDDXXX..XXXX.....",
        ".....XAX..XXDDDAAAAADDDXX..XAX.....",
        ".....XXX.XXXDDAAAAAAADDXXX.XXX.....",
        "....XXXX.XXDDAAAAAAAAADDXX.XXXX....",
        "....XXX..XXDAAAAWWWAAAADXX..XXX....",
        ".XXXXXXXXXDDAAAWWWWWAAADDXXXXXXXXX.",
        "XXXXXXXXXXDDAAAWWWWWAAADDXXXXXXXXXX",
        ".XXXXXXXXXDDAAAWWWWWAAADDXXXXXXXXX.",
        "....XXX..XXDAAAAWWWAAAADXX..XXX....",
        "....XXXX.XXDDAAAAAAAAADDXX.XXXX....",
        ".....XXX.XXXDDAAAAAAADDXXX.XXX.....",
        ".....XAX..XXDDDAAAAADDDXX..XAX.....",
        ".....XXXX..XXXDDDDDDDXXX..XXXX.....",
        "......XXXX..XXXXDDDXXXX..XXXX......",
        ".......XXXX..XXXXXXXXX..XXXX.......",
        ".......XXXXX....XXX....XXXXX.......",
        "........XXXXXXX.XXX.XXXXXXX........",
        "..........XXAXXXXXXXXXAXX..........",
        "...........XXXXXXXXXXXXX...........",
        "..............XXXXXXX..............",
        ".................X................."};
    static final String[] BOSS_CORE_2 = {
        ".................X.................",
        "................XXX................",
        "..............XXXXXXX..............",
        "...........XXXXXXXXXXXXX...........",
        "..........XXAXXXXXXXXXAXX..........",
        "........XXXXXXX.XXX.XXXXXXX........",
        ".......XXXXX....XXX....XXXXX.......",
        ".......XXXX..XXXXXXXXX..XXXX.......",
        "......XXXX..XXXXDDDXXXX..XXXX......",
        ".....XXXX..XXXDDDDDDDXXX..XXXX.....",
        ".....XAX..XXDDDAAAAADDDXX..XAX.....",
        ".....XXX.XXXDDAAAAAAADDXXX.XXX.....",
        "....XXXX.XXDDAAWWWWWAADDXX.XXXX....",
        "....XXX..XXDAAWWWWWWWAADXX..XXX....",
        ".XXXXXXXXXDDAAWWWWWWWAADDXXXXXXXXX.",
        "XXXXXXXXXXDDAAWWWWWWWAADDXXXXXXXXXX",
        ".XXXXXXXXXDDAAWWWWWWWAADDXXXXXXXXX.",
        "....XXX..XXDAAWWWWWWWAADXX..XXX....",
        "....XXXX.XXDDAAWWWWWAADDXX.XXXX....",
        ".....XXX.XXXDDAAAAAAADDXXX.XXX.....",
        ".....XAX..XXDDDAAAAADDDXX..XAX.....",
        ".....XXXX..XXXDDDDDDDXXX..XXXX.....",
        "......XXXX..XXXXDDDXXXX..XXXX......",
        ".......XXXX..XXXXXXXXX..XXXX.......",
        ".......XXXXX....XXX....XXXXX.......",
        "........XXXXXXX.XXX.XXXXXXX........",
        "..........XXAXXXXXXXXXAXX..........",
        "...........XXXXXXXXXXXXX...........",
        "..............XXXXXXX..............",
        ".................X................."};
    static final String[] DRONE_1 = {
        "..X..X..",
        ".XXXXXX.",
        "XX.XX.XX",
        "XXXXXXXX",
        ".X.XX.X.",
        "X..XX..X",
        "..X..X.."};
    static final String[] DRONE_2 = {
        "..X..X..",
        ".XXXXXX.",
        "XX.XX.XX",
        "XXXXXXXX",
        "X..XX..X",
        ".X.XX.X.",
        "..X..X.."};
    static final String[] IC_CHARGE = {
        "....X....",
        "...XXX...",
        "..XXXXX..",
        "....X....",
        "....X....",
        ".X..X..X.",
        ".X.XXX.X.",
        ".X..X..X.",
        "...XXX..."};
    static final String[] IC_DASH = {
        "X...X....",
        "XX..XX...",
        "XXX.XXX..",
        "XXXXXXXX.",
        "XXX.XXX..",
        "XX..XX...",
        "X...X....",
        ".........",
        "........."};
    static final String[] IC_TEAM = {
        "XXXXXXXXX",
        "XXXX.XXXX",
        "XXXX.XXXX",
        "XX.....XX",
        "XXXX.XXXX",
        ".XXX.XXX.",
        "..XXXXX..",
        "...XXX...",
        "....X...."};


    // ---- fase 4: jefe final (Leviatán)
    static final String[] BOSS_FINAL_1 = {
        "......AAAA......................XX......................AAAA......",
        "......AAAA..................X...XX...X..................AAAA......",
        ".....XXXXXX.............X...X..XXXX..X...X.............XXXXXX.....",
        ".....XXXXXX.........XXXXXXXXXXXXXXXXXXXXXXXXXX.........XXXXXX.....",
        ".....XXXXXX.........XXXXXXXXXXXXXXXXXXXXXXXXXX.........XXXXXX.....",
        ".....XXXXXX........XXXXXXXXXXXXXXXXXXXXXXXXXXXX........XXXXXX.....",
        "....XXXXXXXX......XXXXXXXXXXXXDDDDDDXXXXXXXXXXXX......XXXXXXXX....",
        "....XXXXXXXX.....XXXXXXXXXXXDDDDDDDDDDXXXXXXXXXXX.....XXXXXXXX....",
        "....XXDDDDXX......XX..XX..XDDDDXXXXDDDDX..XX..XX......XXDDDDXX....",
        "....XXDDDDXX...X..XX..XX..DDDXXXXXXXXDDD..XX..XX..X...XXDDDDXX....",
        "....XXXXXXXX..XXXXXXXXXXXDDDX..XXXX..XDDDXXXXXXXXXXX..XXXXXXXX....",
        "....XXXXXXXX.XXXXXXXXXXXDDDX.XXAAAAXX.XDDDXXXXXXXXXXX.XXXXXXXX....",
        "....XXXXXXXXXXXXXXXXXXDDDDXX.XAAAAAAX.XXDDDDXXXXXXXXXXXXXXXXXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDX.XAAAWWAAAX.XDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDXXXAAWWWWAAXXXDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXXXXXXXXXXXXXXXXXXDDDXXAAAWWWWAAAXXDDDXXXXXXXXXXXXXXXXXXX....",
        "....XXXXXXXXXXXXXXXXXXXXDDXXXAAWWWWAAXXXDDXXXXXXXXXXXXXXXXXXXX....",
        "....XXXXXXXXXXWXXAXXWXXADDW.XAAAWWAAAX.WDDAXXWXXAXXWXXXXXXXXXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDXX.XAAAAAAX.XXDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDDX.XXAAAAXX.XDDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXXXXXXXXXXXXXXXXXXXXDDDX..XXXX..XDDDXXXXXXXXXXXXXXXXXXXXX....",
        "...XXXXXXXXXXXXXXXXXXXXXXXDDDXXXXXXXXDDDXXXXXXXXXXXXXXXXXXXXXXX...",
        "..XXXXXXXXXXXXXXXXXXXXXXXXXDDDDXXXXDDDDXXXXXXXXXXXXXXXXXXXXXXXXX..",
        ".XXXXXXXXXXXXXXXXXXXXXXXXXXXDDDDDDDDDDXXXXXXXXXXXXXXXXXXXXXXXXXXX.",
        ".XXXXXXDDXXXXXXXXXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXXXXXXXXXDDXXXXXX.",
        ".......DD..........XXXXXXXXXXXXXXXXXXXXXXXXXXXX..........DD.......",
        ".......DD...........XXXXXXXXXXXXXXXXXXXXXXXXXX...........DD.......",
        "....................XXXX.XXXXXXXXXXXXXXXX.XXXX....................",
        "....................XAAX....XXXXXXXXXX....XAAX....................",
        "....................XAAX......XXXXXX......XAAX....................",
        ".....................AA.......XXXXXX.......AA....................."};
    static final String[] BOSS_FINAL_2 = {
        "......WWWW......................XX......................WWWW......",
        "......WWWW..................X...XX...X..................WWWW......",
        ".....XXXXXX.............X...X..XXXX..X...X.............XXXXXX.....",
        ".....XXXXXX.........XXXXXXXXXXXXXXXXXXXXXXXXXX.........XXXXXX.....",
        ".....XXXXXX.........XXXXXXXXXXXXXXXXXXXXXXXXXX.........XXXXXX.....",
        ".....XXXXXX........XXXXXXXXXXXXXXXXXXXXXXXXXXXX........XXXXXX.....",
        "....XXXXXXXX......XXXXXXXXXXXXDDDDDDXXXXXXXXXXXX......XXXXXXXX....",
        "....XXXXXXXX.....XXXXXXXXXXXDDDDDDDDDDXXXXXXXXXXX.....XXXXXXXX....",
        "....XXDDDDXX......XX..XX..XDDDDXXXXDDDDX..XX..XX......XXDDDDXX....",
        "....XXDDDDXX...X..XX..XX..DDDXXXXXXXXDDD..XX..XX..X...XXDDDDXX....",
        "....XXXXXXXX..XXXXXXXXXXXDDDX..XXXX..XDDDXXXXXXXXXXX..XXXXXXXX....",
        "....XXXXXXXX.XXXXXXXXXXXDDDX.XXAAAAXX.XDDDXXXXXXXXXXX.XXXXXXXX....",
        "....XXXXXXXXXXXXXXXXXXDDDDXX.XAWWWWAX.XXDDDDXXXXXXXXXXXXXXXXXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDX.XAWWWWWWAX.XDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDXXXAWWWWWWAXXXDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXXXXXXXXXXXXXXXXXXDDDXXAAWWWWWWAAXXDDDXXXXXXXXXXXXXXXXXXX....",
        "....XXXXXXXXXXXXXXXXXXXXDDXXXAWWWWWWAXXXDDXXXXXXXXXXXXXXXXXXXX....",
        "....XXXXXXXXXXAXXWXXAXXWDDA.XWWWWWWWWX.ADDWXXAXXWXXAXXXXXXXXXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDXX.XAWWWWAX.XXDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXDDDDXXXXXXXXXXXXXXDDDX.XXAAAAXX.XDDDXXXXXXXXXXXXXXDDDDXX....",
        "....XXXXXXXXXXXXXXXXXXXXXDDDX..XXXX..XDDDXXXXXXXXXXXXXXXXXXXXX....",
        "...XXXXXXXXXXXXXXXXXXXXXXXDDDXXXXXXXXDDDXXXXXXXXXXXXXXXXXXXXXXX...",
        "..XXXXXXXXXXXXXXXXXXXXXXXXXDDDDXXXXDDDDXXXXXXXXXXXXXXXXXXXXXXXXX..",
        ".XXXXXXXXXXXXXXXXXXXXXXXXXXXDDDDDDDDDDXXXXXXXXXXXXXXXXXXXXXXXXXXX.",
        ".XXXXXXDDXXXXXXXXXXXXXXXXXXXXXDDDDDDXXXXXXXXXXXXXXXXXXXXXDDXXXXXX.",
        ".......DD..........XXXXXXXXXXXXXXXXXXXXXXXXXXXX..........DD.......",
        ".......DD...........XXXXXXXXXXXXXXXXXXXXXXXXXX...........DD.......",
        "....................XXXX.XXXXXXXXXXXXXXXX.XXXX....................",
        "....................XWWX....XXXXXXXXXX....XWWX....................",
        "....................XWWX......XXXXXX......XWWX....................",
        ".....................WW.......XXXXXX.......WW....................."};

    static void sprites3() throws IOException {
        sprite("boss_destroyer_1.png", BOSS_DESTROYER_1, 0xFF4F6D, 0xFFB02E); sprite("boss_destroyer_2.png", BOSS_DESTROYER_2, 0xFF4F6D, 0xFFB02E);
        sprite("boss_carrier_1.png", BOSS_CARRIER_1, 0xFFB02E, 0x4DE1FF);     sprite("boss_carrier_2.png", BOSS_CARRIER_2, 0xFFB02E, 0x4DE1FF);
        sprite("boss_core_1.png", BOSS_CORE_1, 0x4D8DFF, 0x4DE1FF);           sprite("boss_core_2.png", BOSS_CORE_2, 0x4D8DFF, 0x4DE1FF);
        sprite("boss_final_1.png", BOSS_FINAL_1, 0xB03BFF, 0xFF3B8D); sprite("boss_final_2.png", BOSS_FINAL_2, 0xB03BFF, 0xFF3B8D);
        sprite("drone_1.png", DRONE_1, 0xFF8A2B, 0);                           sprite("drone_2.png", DRONE_2, 0xFF8A2B, 0);
        capsule("pu_charge.png", IC_CHARGE, 0x4DE1FF);
        capsule("pu_dash.png", IC_DASH, 0x9B5CFF);
        capsule("pu_team.png", IC_TEAM, 0x39FF88);
    }

    // ================================================================== SONIDOS DE LA FASE 3 (generador propio: no altera los anteriores)
    static final Random RND3 = new Random(2026);

    static void sounds3() throws IOException {
        // sirena de «JEFE INMINENTE»: 3 subidas y bajadas de tono
        write("boss_warning.wav", gen(2.6, (t, d) -> {
            double ph = 620 * t - 280 / (2 * Math.PI * 1.15) * Math.sin(2 * Math.PI * 1.15 * t);
            return (sq(ph) * 0.5 + Math.sin(2 * Math.PI * ph) * 0.5) * env(t, d, 0.02) * 0.34; }));
        // rugido de entrada: grave que baja con gruñido y ruido
        final double[] lpA = {0};
        write("boss_roar.wav", gen(1.7, (t, d) -> { lpA[0] += 0.08 * ((RND3.nextDouble() * 2 - 1) - lpA[0]);
            double growl = 0.6 + 0.4 * Math.sin(2 * Math.PI * 22 * t);
            return (saw(phaseSweep(t, 95, 38, d)) * 0.55 * growl + lpA[0] * 1.6) * env(t, d, 0.05) * Math.min(1, (d - t) / 0.5) * 0.7; }));
        // aviso de ataque: dos pitidos que suben (se oye antes de los ataques peligrosos)
        write("boss_telegraph.wav", gen(0.5, (t, d) -> sq(phaseSweep(t, 520, 1150, d)) * (((int) (t * 14)) % 2 == 0 ? 1 : 0.25) * env(t, d, 0.005) * 0.3));
        // láser: zumbido grave con ruido
        final double[] lpB = {0};
        write("boss_beam.wav", gen(0.75, (t, d) -> { lpB[0] += 0.25 * ((RND3.nextDouble() * 2 - 1) - lpB[0]);
            return (saw(phaseSweep(t, 220, 70, d)) * 0.5 + Math.sin(2 * Math.PI * phaseSweep(t, 900, 200, d)) * 0.3 + lpB[0]) * env(t, d, 0.004) * Math.pow(1 - t / d, 0.6) * 0.65; }));
        // impacto sobre el jefe: golpe seco
        final double[] lpC = {0};
        write("boss_hit.wav", gen(0.14, (t, d) -> { lpC[0] += 0.4 * ((RND3.nextDouble() * 2 - 1) - lpC[0]);
            return (Math.sin(2 * Math.PI * phaseSweep(t, 200, 80, d)) * 0.7 + lpC[0] * 0.5) * env(t, d, 0.002) * Math.exp(-t * 18) * 0.7; }));
        // cambio de fase: barrido descendente con acorde
        write("boss_phase.wav", gen(1.0, (t, d) -> (sq(phaseSweep(t, 900, 150, d)) * 0.35 + Math.sin(2 * Math.PI * 110 * t) * 0.4 + Math.sin(2 * Math.PI * 165 * t) * 0.25)
                * env(t, d, 0.01) * Math.pow(1 - t / d, 0.8) * 0.6));
        // derrota: explosión larga con retumbo y crujidos
        final double[] lpD = {0};
        write("boss_death.wav", gen(3.0, (t, d) -> { lpD[0] += 0.1 * ((RND3.nextDouble() * 2 - 1) - lpD[0]);
            double crack = ((int) (t * 9)) % 2 == 0 ? 1.0 : 0.55;
            return (lpD[0] * 2.4 * crack + Math.sin(2 * Math.PI * phaseSweep(t, 90, 24, d)) * 0.9) * Math.exp(-t * 1.1) * env(t, d, 0.004) * 0.75; }));
        // victoria de sector: fanfarria ascendente
        write("sector_clear.wav", notes(new double[]{523.25, 659.25, 783.99, 1046.5, 783.99, 1046.5, 1318.5, 1568.0}, 0.16, true, 0.3));
        // disparo cargado: aviso de carga completa y disparo
        write("charge_ready.wav", notes(new double[]{1318.5, 1760.0}, 0.07, true, 0.25));
        final double[] lpE = {0};
        write("charge_shot.wav", gen(0.45, (t, d) -> { lpE[0] += 0.3 * ((RND3.nextDouble() * 2 - 1) - lpE[0]);
            return (Math.sin(2 * Math.PI * phaseSweep(t, 300, 1900, d)) * 0.6 + sq(phaseSweep(t, 150, 600, d)) * 0.2 + lpE[0] * 0.3) * env(t, d, 0.004) * Math.pow(1 - t / d, 0.7) * 0.6; }));
        // esquiva: soplo de aire que sube
        final double[] lpF = {0};
        write("dash.wav", gen(0.24, (t, d) -> { lpF[0] += (0.1 + 0.5 * t / d) * ((RND3.nextDouble() * 2 - 1) - lpF[0]);
            return lpF[0] * 2.2 * Math.sin(Math.PI * t / d) * 0.6; }));
        // escudo de equipo: acorde suave y brillante
        write("team.wav", notes(new double[]{523.25, 783.99, 1046.5, 1568.0}, 0.08, false, 0.35));
    }

    static void sprite(String name, String[] rows, int main, int accent) throws IOException {
        int w = rows[0].length();
        for (String row : rows) if (row.length() != w) throw new IllegalStateException("Fila irregular en " + name);
        ImageIO.write(shaded(rows, main, accent, SCALE), "png", imgDir.resolve(name).toFile());
    }

    /** Convierte el mapa de caracteres en imagen con sombreado automático por vecindad. */
    static BufferedImage shaded(String[] rows, int main, int accent, int s) {
        int h = rows.length, w = rows[0].length();
        boolean[][] fill = new boolean[h][w];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) fill[y][x] = rows[y].charAt(x) != '.';
        // huecos cerrados (no alcanzables desde fuera) = ojos
        boolean[][] outside = new boolean[h + 2][w + 2];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{0, 0}); outside[0][0] = true;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int ny = c[0] + d[0], nx = c[1] + d[1];
                if (ny < 0 || nx < 0 || ny > h + 1 || nx > w + 1 || outside[ny][nx]) continue;
                boolean solid = ny >= 1 && ny <= h && nx >= 1 && nx <= w && fill[ny - 1][nx - 1];
                if (!solid) { outside[ny][nx] = true; q.add(new int[]{ny, nx}); }
            }
        }
        BufferedImage img = new BufferedImage(w * s, h * s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Color base = new Color(main);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                char c = rows[y].charAt(x);
                Color col;
                if (c == '.') {
                    if (outside[y + 1][x + 1]) continue;
                    col = new Color(0x0A0A2A);                           // ojo / ventana oscura
                } else if (c == 'W') col = new Color(0xF4F6FF);
                else if (c == 'A') col = new Color(accent);
                else if (c == 'L') col = mix(base, Color.WHITE, 0.55);
                else if (c == 'D') col = mix(base, Color.BLACK, 0.45);
                else {
                    boolean top = y == 0 || !fill[y - 1][x];
                    boolean bottom = y == h - 1 || !fill[y + 1][x];
                    boolean side = x == 0 || x == w - 1 || !fill[y][x - 1] || !fill[y][x + 1];
                    if (top) col = mix(base, Color.WHITE, 0.38);
                    else if (bottom) col = mix(base, Color.BLACK, 0.42);
                    else if (side) col = mix(base, Color.BLACK, 0.18);
                    else col = mix(base, Color.BLACK, 0.10 * y / (h - 1.0));
                }
                g.setColor(col);
                g.fillRect(x * s, y * s, s, s);
            }
        }
        g.dispose();
        return img;
    }

    static void capsule(String name, String[] icon, int color) throws IOException {
        int n = 11;
        BufferedImage img = new BufferedImage(n * SCALE, n * SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Color c = new Color(color);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            boolean corner = (x == 0 || x == n - 1) && (y == 0 || y == n - 1);
            if (corner) continue;
            boolean ring = x == 0 || y == 0 || x == n - 1 || y == n - 1;
            g.setColor(ring ? c : new Color(0x0A0F2E));
            g.fillRect(x * SCALE, y * SCALE, SCALE, SCALE);
        }
        BufferedImage ic = shaded(icon, color, 0, SCALE);
        g.drawImage(ic, SCALE, SCALE, null);
        g.dispose();
        ImageIO.write(img, "png", imgDir.resolve(name).toFile());
    }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t), (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ================================================================== SONIDOS
    static final Random RND = new Random(42);

    static void sounds() throws IOException {
        write("shoot.wav", gen(0.18, (t, d) -> sq(phaseSweep(t, 1300, 350, d)) * env(t, d, 0.01) * 0.35));
        write("shoot2.wav", gen(0.20, (t, d) -> sq(phaseSweep(t, 900, 220, d)) * env(t, d, 0.01) * 0.33));
        write("enemy_shoot.wav", gen(0.28, (t, d) -> saw(phaseSweep(t, 420, 110, d)) * env(t, d, 0.01) * 0.30));
        final double[] lp = {0};
        write("explosion.wav", gen(0.45, (t, d) -> { lp[0] += 0.35 * ((RND.nextDouble() * 2 - 1) - lp[0]); return lp[0] * env(t, d, 0.005) * 1.4 * Math.pow(1 - t / d, 1.5); }));
        final double[] lp2 = {0};
        write("hit.wav", gen(0.7, (t, d) -> { lp2[0] += 0.5 * ((RND.nextDouble() * 2 - 1) - lp2[0]);
            return (lp2[0] * 1.1 + sq(phaseSweep(t, 260, 45, d)) * 0.5) * env(t, d, 0.005) * 0.55 * (1 - t / d); }));
        write("ufo.wav", gen(0.8, (t, d) -> Math.sin(2 * Math.PI * 600 * t + (200 / 5.0) * (1 - Math.cos(2 * Math.PI * 5 * t))) * 0.22));
        write("ufo_hit.wav", gen(0.6, (t, d) -> Math.sin(2 * Math.PI * (300 * t + 900 * t * t / d) + 6 * Math.sin(2 * Math.PI * 25 * t)) * env(t, d, 0.01) * 0.4 * (1 - t / d)));
        write("level_up.wav", notes(new double[]{523.25, 659.25, 783.99, 1046.5}, 0.13, true, 0.3));
        write("game_over.wav", notes(new double[]{392.0, 329.63, 261.63, 196.0}, 0.3, false, 0.35));
        write("armor_hit.wav", gen(0.18, (t, d) -> (Math.sin(2 * Math.PI * 900 * t) + Math.sin(2 * Math.PI * 1370 * t) * 0.6) * 0.5 * env(t, d, 0.002) * Math.exp(-t * 28) * 0.55));
        write("click.wav", gen(0.06, (t, d) -> sq(1000 * t) * env(t, d, 0.002) * 0.25));
        // --- nuevos en la fase 2
        write("powerup.wav", notes(new double[]{659.25, 880.0, 1174.66, 1568.0}, 0.07, true, 0.28));          // arpegio brillante
        write("powerup_end.wav", gen(0.22, (t, d) -> sq(phaseSweep(t, 700, 350, d)) * env(t, d, 0.004) * 0.22 * (1 - t / d)));
        write("shield_hit.wav", gen(0.30, (t, d) -> (Math.sin(2 * Math.PI * phaseSweep(t, 1800, 500, d)) * 0.5 + sq(phaseSweep(t, 300, 150, d)) * 0.25) * env(t, d, 0.003) * Math.exp(-t * 7) * 0.7));
        write("life_up.wav", notes(new double[]{523.25, 659.25, 783.99, 1046.5, 1318.5}, 0.09, true, 0.3));
        final double[] lp3 = {0};
        write("bomb.wav", gen(1.0, (t, d) -> { lp3[0] += 0.12 * ((RND.nextDouble() * 2 - 1) - lp3[0]);
            return (lp3[0] * 2.0 + Math.sin(2 * Math.PI * phaseSweep(t, 120, 30, d)) * 0.8) * Math.exp(-t * 3.2) * env(t, d, 0.004) * 0.75; }));
    }

    interface Fn { double at(double t, double dur); }

    static double[] gen(double dur, Fn f) {
        double[] s = new double[(int) (dur * SR)];
        for (int i = 0; i < s.length; i++) s[i] = f.at(i / (double) SR, dur);
        return s;
    }
    static double phaseSweep(double t, double f0, double f1, double d) { return f0 * t + (f1 - f0) * t * t / (2 * d); }
    static double sq(double cycles) { return (cycles - Math.floor(cycles)) < 0.5 ? 1 : -1; }
    static double pulse(double cycles, double duty) { return (cycles - Math.floor(cycles)) < duty ? 1 : -1; }
    static double saw(double cycles) { return 2 * (cycles - Math.floor(cycles)) - 1; }
    static double env(double t, double d, double attack) { return Math.min(1, t / attack) * Math.min(1, (d - t) / 0.02); }

    static double[] notes(double[] freqs, double len, boolean square, double amp) {
        double[] out = new double[(int) (freqs.length * len * SR) + (int) (0.25 * SR)];
        for (int n = 0; n < freqs.length; n++) {
            int start = (int) (n * len * SR);
            int total = (int) ((len + (n == freqs.length - 1 ? 0.25 : 0.0)) * SR);
            for (int i = 0; i < total && start + i < out.length; i++) {
                double t = i / SR, c = freqs[n] * t;
                double w = square ? sq(c) * 0.6 + Math.sin(2 * Math.PI * c) * 0.4 : (Math.abs(((c % 1) * 4) - 2) - 1);
                out[start + i] += w * amp * Math.min(1, t / 0.005) * Math.exp(-t * (square ? 6 : 3.5));
            }
        }
        return out;
    }

    /** Bucle arcade de 32 s a 120 BPM: bajo, arpegio, bombo, caja y charles. Todas las notas decaen antes del siguiente tiempo. */

    static void write(String name, double[] samples) throws IOException {
        byte[] pcm = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            int v = (int) Math.max(-32767, Math.min(32767, samples[i] * 32767));
            pcm[2 * i] = (byte) (v & 0xFF);
            pcm[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
        try (AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(pcm), fmt, samples.length)) {
            AudioSystem.write(ais, AudioFileFormat.Type.WAVE, sndDir.resolve(name).toFile());
        }
    }
}
