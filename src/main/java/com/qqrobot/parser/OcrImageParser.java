package com.qqrobot.parser;

/**
 * OCR 图片解析器 - 暂未启用
 * 启用步骤:
 * 1. 在 pom.xml 中取消注释 Tess4J 依赖
 * 2. 安装 Tesseract-OCR: https://github.com/UB-Mannheim/tesseract/wiki
 * 3. 安装时勾选中文简体语言包 (chi_sim)
 * 4. 取消此文件的 @Component 注解和 Tess4J import
 */
public class OcrImageParser {

    public String parseImage(java.io.File imageFile) {
        return "";
    }
}
