package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatermarkLayoutsTest {

    @Test
    fun `平铺行列数能覆盖区域且留出边缘余量`() {
        val (columns, rows) = WatermarkLayouts.tileGrid(
            areaWidth = 1000f,
            areaHeight = 800f,
            stepX = 200f,
            stepY = 100f,
        )
        // 1000/200=5 列、800/100=8 行，各加 2 格余量
        assertEquals(7, columns)
        assertEquals(10, rows)
        // 覆盖范围必须大于容器本身，否则旋转后四角会漏
        assertTrue(columns * 200f >= 1000f)
        assertTrue(rows * 100f >= 800f)
    }

    @Test
    fun `步长为零或负数时不产生网格`() {
        assertEquals(0 to 0, WatermarkLayouts.tileGrid(1000f, 800f, 0f, 100f))
        assertEquals(0 to 0, WatermarkLayouts.tileGrid(1000f, 800f, 200f, -1f))
        assertEquals(0 to 0, WatermarkLayouts.tileGrid(0f, 800f, 200f, 100f))
    }

    @Test
    fun `九宫格锚点落在预期位置`() {
        val padding = 20f
        val canvasW = 400f
        val canvasH = 300f
        val blockW = 100f
        val blockH = 40f

        val topLeft = WatermarkLayouts.anchorPoint(
            WatermarkAnchor.TOP_LEFT, canvasW, canvasH, blockW, blockH, padding,
        )
        assertEquals(20f, topLeft.x, 0.01f)
        assertEquals(20f, topLeft.y, 0.01f)

        val center = WatermarkLayouts.anchorPoint(
            WatermarkAnchor.CENTER, canvasW, canvasH, blockW, blockH, padding,
        )
        assertEquals(150f, center.x, 0.01f)
        assertEquals(130f, center.y, 0.01f)

        val bottomRight = WatermarkLayouts.anchorPoint(
            WatermarkAnchor.BOTTOM_RIGHT, canvasW, canvasH, blockW, blockH, padding,
        )
        assertEquals(280f, bottomRight.x, 0.01f)
        assertEquals(240f, bottomRight.y, 0.01f)
    }

    @Test
    fun `四角坐标互不重复且都在画布内`() {
        val points = WatermarkLayouts.cornerPoints(
            canvasWidth = 400f,
            canvasHeight = 300f,
            blockWidth = 100f,
            blockHeight = 40f,
            padding = 10f,
        )
        assertEquals(4, points.size)
        assertEquals(4, points.toSet().size)
        points.forEach { mark ->
            assertTrue(mark.x >= 0f && mark.x + 100f <= 400f)
            assertTrue(mark.y >= 0f && mark.y + 40f <= 300f)
        }
    }

    @Test
    fun `旋转包围盒按对角线增长`() {
        assertEquals(500f, WatermarkLayouts.rotatedDiagonal(300f, 400f), 0.5f)
        assertEquals(0f, WatermarkLayouts.rotatedDiagonal(0f, 0f), 0.01f)
    }
}
