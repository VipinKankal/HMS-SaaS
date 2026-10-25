package com.hms.modules.pricing.service;

import com.hms.common.exception.BusinessValidationException;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.util.*;
import java.util.zip.ZipInputStream;

/** Bounded, data-only XLSX reader. No macros, formula evaluation, external entities or filesystem extraction. */
final class LaboratoryWorkbookReader {
    private LaboratoryWorkbookReader() {}
    static List<List<String>> read(byte[] bytes) {
        try {
            Map<String,byte[]> entries=new HashMap<>();int total=0,files=0;
            try(var zip=new ZipInputStream(new ByteArrayInputStream(bytes))) {
                java.util.zip.ZipEntry entry;
                while((entry=zip.getNextEntry())!=null) {
                    if(++files>100) throw new IOException("Too many workbook entries");
                    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
                    while((count=zip.read(buffer))!=-1) {
                        total+=count;if(total>10_000_000) throw new IOException("Expanded workbook exceeds 10 MB");
                        out.write(buffer,0,count);
                    }
                    if(entry.getName().equals("xl/sharedStrings.xml") || entry.getName().equals("xl/worksheets/sheet1.xml")) entries.put(entry.getName(),out.toByteArray());
                }
            }
            List<String> strings=new ArrayList<>();
            if(entries.containsKey("xl/sharedStrings.xml")) {
                var nodes=xml(entries.get("xl/sharedStrings.xml")).getElementsByTagName("si");
                for(int i=0;i<nodes.getLength();i++) strings.add(text(nodes.item(i),"t"));
            }
            if(!entries.containsKey("xl/worksheets/sheet1.xml")) throw new IOException("The workbook must contain a first worksheet");
            NodeList sheet=xml(entries.get("xl/worksheets/sheet1.xml")).getElementsByTagName("row");
            if(sheet.getLength()>501) throw new IOException("Maximum 500 data rows");
            List<List<String>> rows=new ArrayList<>();
            for(int i=0;i<sheet.getLength();i++) {
                List<String> row=new ArrayList<>(Collections.nCopies(8,""));
                NodeList cells=((Element)sheet.item(i)).getElementsByTagName("c");
                for(int j=0;j<cells.getLength();j++) {
                    Element c=(Element)cells.item(j);String ref=c.getAttribute("r");int col=0;
                    for(char ch:ref.toCharArray()) {if(!Character.isLetter(ch)) break;col=col*26+Character.toUpperCase(ch)-'A'+1;}
                    if(col<1 || col>8) throw new IOException("Only the 8 template columns are accepted");
                    if(c.getElementsByTagName("f").getLength()>0) throw new IOException("Formula cells are not supported; paste values before importing");
                    String value=text(c,"v");
                    if("s".equals(c.getAttribute("t"))) value=strings.get(Integer.parseInt(value));
                    if("inlineStr".equals(c.getAttribute("t"))) value=text(c,"t");
                    row.set(col-1,value.trim());
                }
                rows.add(row);
            }
            return rows;
        } catch(Exception ex) {
            throw new BusinessValidationException("LAB_WORKBOOK_INVALID","Invalid XLSX workbook: "+ex.getMessage());
        }
    }
    private static Document xml(byte[] bytes) throws Exception {
        var factory=DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD,"");
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
        factory.setXIncludeAware(false);factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
    }
    private static String text(Node node,String tag) {
        NodeList parts=((Element)node).getElementsByTagName(tag);StringBuilder out=new StringBuilder();
        for(int i=0;i<parts.getLength();i++) out.append(parts.item(i).getTextContent());return out.toString();
    }
    static byte[] write(List<List<String>> rows) {
        try {
            ByteArrayOutputStream output=new ByteArrayOutputStream();
            try(var zip=new java.util.zip.ZipOutputStream(output)) {
                entry(zip,"[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
                entry(zip,"_rels/.rels","<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
                entry(zip,"xl/workbook.xml","<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Doctor Fees\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
                entry(zip,"xl/_rels/workbook.xml.rels","<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
                StringBuilder sheet=new StringBuilder("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
                for(int i=0;i<rows.size();i++) {
                    sheet.append("<row r=\"").append(i+1).append("\">");
                    for(int col=0;col<rows.get(i).size();col++) sheet.append("<c r=\"").append((char)('A'+col)).append(i+1)
                        .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escape(rows.get(i).get(col))).append("</t></is></c>");
                    sheet.append("</row>");
                }
                sheet.append("</sheetData></worksheet>");entry(zip,"xl/worksheets/sheet1.xml",sheet.toString());
            }
            return output.toByteArray();
        } catch(IOException ex) {throw new IllegalStateException("Could not write fee workbook",ex);}
    }
    private static void entry(java.util.zip.ZipOutputStream zip,String name,String xml) throws IOException {
        zip.putNextEntry(new java.util.zip.ZipEntry(name));zip.write(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();
    }
    private static String escape(String text) {
        return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");
    }
}
