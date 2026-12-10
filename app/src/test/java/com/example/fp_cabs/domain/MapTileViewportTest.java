package com.example.fp_cabs.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MapTileViewportTest {
    private static final double DENSITY = 2.75;
    private static final double W = 968;
    private static final double H = 946;
    private static final double PAD = 80;

    private static final double[] TUGU = {112.7378, -7.2459};
    private static final double[] BUNGKUL = {112.7397, -7.2913};
    private static final double[] KENJERAN = {112.7956, -7.2460};

    private static MapTileViewport fit(double[]... points) {
        return MapTileViewport.fit(Arrays.asList(points), W, H, PAD, DENSITY);
    }

    @Test
    public void noPointsOrNoSize_returnsNull() {
        assertNull(MapTileViewport.fit(Collections.emptyList(), W, H, PAD, DENSITY));
        assertNull(MapTileViewport.fit(Collections.singletonList(TUGU), 0, H, PAD, DENSITY));
    }

    @Test
    public void allPointsStayInsidePadding() {
        MapTileViewport v = fit(TUGU, BUNGKUL, KENJERAN);
        assertNotNull(v);
        for (double[] p : new double[][]{TUGU, BUNGKUL, KENJERAN}) {
            assertTrue(v.xOf(p[0]) >= PAD - 1 && v.xOf(p[0]) <= W - PAD + 1);
            assertTrue(v.yOf(p[1]) >= PAD - 1 && v.yOf(p[1]) <= H - PAD + 1);
        }
        // Utara di atas, timur di kanan.
        assertTrue(v.yOf(TUGU[1]) < v.yOf(BUNGKUL[1]));
        assertTrue(v.xOf(TUGU[0]) < v.xOf(KENJERAN[0]));
    }

    @Test
    public void tilesCoverWholeFrameWithoutExcess() {
        MapTileViewport v = fit(TUGU, BUNGKUL, KENJERAN);
        List<MapTileViewport.Tile> tiles = v.tiles();
        assertFalse(tiles.isEmpty());
        assertTrue("tile: " + tiles.size(), tiles.size() <= 16);
        MapTileViewport.Tile first = tiles.get(0);
        MapTileViewport.Tile last = tiles.get(tiles.size() - 1);
        assertTrue(v.tileLeft(first) <= 0 && v.tileTop(first) <= 0);
        assertTrue(v.tileLeft(last) + v.tileSize(last) >= W);
        assertTrue(v.tileTop(last) + v.tileSize(last) >= H);
    }

    @Test
    public void tileAddressMatchesStandardSlippyMap() {
        // Tugu Pahlawan di z/x/y baku: rumus OSM "slippy map tilenames".
        MapTileViewport v = fit(TUGU);
        MapTileViewport.Tile hit = null;
        for (MapTileViewport.Tile t : v.tiles()) {
            float l = v.tileLeft(t);
            float top = v.tileTop(t);
            if (v.xOf(TUGU[0]) >= l && v.xOf(TUGU[0]) < l + v.tileSize(t)
                    && v.yOf(TUGU[1]) >= top && v.yOf(TUGU[1]) < top + v.tileSize(t)) {
                hit = t;
            }
        }
        assertNotNull(hit);
        double n = Math.pow(2, hit.z);
        double rad = Math.toRadians(TUGU[1]);
        int x = (int) Math.floor((TUGU[0] + 180) / 360 * n);
        int y = (int) Math.floor((1 - Math.log(Math.tan(rad) + 1 / Math.cos(rad)) / Math.PI) / 2 * n);
        assertEquals(new MapTileViewport.Tile(hit.z, x, y), hit);
    }

    @Test
    public void singlePoint_isCenteredAndNotOverzoomed() {
        MapTileViewport v = fit(TUGU);
        assertEquals(W / 2, v.xOf(TUGU[0]), 1);
        assertEquals(H / 2, v.yOf(TUGU[1]), 1);
        assertTrue(v.tileZoom() <= 16);
    }
}
