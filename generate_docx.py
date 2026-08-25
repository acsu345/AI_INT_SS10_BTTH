import os
from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
import re

def create_rikkei_docx(md_path, docx_path):
    doc = Document()
    
    # 1. Margins
    sections = doc.sections
    for section in sections:
        section.top_margin = Inches(0.78)
        section.bottom_margin = Inches(0.78)
        section.left_margin = Inches(0.78)
        section.right_margin = Inches(0.78)
        
        # Header
        header = section.header
        header_para = header.paragraphs[0]
        header_para.text = "Rikkei Education - Java Core Training Standards"
        header_para.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        for run in header_para.runs:
            run.font.name = 'Calibri'
            run.font.size = Pt(8.5)
            run.font.color.rgb = RGBColor(0x88, 0x88, 0x88)
            
        # Footer
        footer = section.footer
        footer_para = footer.paragraphs[0]
        footer_para.text = "Tài liệu Đào tạo Nội bộ | Rikkei Education © 2026"
        footer_para.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for run in footer_para.runs:
            run.font.name = 'Calibri'
            run.font.size = Pt(9)
            run.font.color.rgb = RGBColor(0x77, 0x77, 0x77)

    # Styles
    styles = doc.styles
    style_normal = styles['Normal']
    style_normal.font.name = 'Calibri'
    style_normal.font.size = Pt(11)
    style_normal.font.color.rgb = RGBColor(0x26, 0x26, 0x26)
    
    with open(md_path, 'r', encoding='utf-8') as f:
        lines = f.readlines()
        
    in_code_block = False
    code_content = []
    
    def add_code_block(content):
        # Tạo bảng 1 ô cho code block theo chuẩn
        table = doc.add_table(rows=1, cols=1)
        table.style = 'Table Grid'
        cell = table.cell(0, 0)
        
        # Format nền và viền nếu có thể, python-docx mặc định table hơi hạn chế, 
        # nên ta set font cho text bên trong
        p = cell.paragraphs[0]
        run = p.add_run(content)
        run.font.name = 'Consolas'
        run.font.size = Pt(9.5)
        run.font.color.rgb = RGBColor(0x24, 0x29, 0x2E)
    
    def add_heading(text, level):
        p = doc.add_heading(text, level=level)
        for run in p.runs:
            if level <= 2:
                run.font.color.rgb = RGBColor(0x1F, 0x4E, 0x78)
            else:
                run.font.color.rgb = RGBColor(0x2E, 0x75, 0xB6)
                
    for line in lines:
        line = line.strip('\n')
        
        if line.startswith('```'):
            if in_code_block:
                add_code_block('\n'.join(code_content))
                code_content = []
                in_code_block = False
            else:
                in_code_block = True
            continue
            
        if in_code_block:
            code_content.append(line)
            continue
            
        if line.startswith('# '):
            add_heading(line[2:], 1)
        elif line.startswith('## '):
            add_heading(line[3:], 2)
        elif line.startswith('### '):
            add_heading(line[4:], 3)
        elif line.startswith('- '):
            # Parse bullet and bold text
            p = doc.add_paragraph(style='List Bullet')
            text = line[2:]
            parts = re.split(r'(\*\*.*?\*\*)', text)
            for part in parts:
                if part.startswith('**') and part.endswith('**'):
                    run = p.add_run(part[2:-2])
                    run.bold = True
                else:
                    p.add_run(part)
        elif line == '---':
            doc.add_paragraph()
        elif line.strip() == '':
            doc.add_paragraph()
        else:
            p = doc.add_paragraph()
            parts = re.split(r'(\*\*.*?\*\*)', line)
            for part in parts:
                if part.startswith('**') and part.endswith('**'):
                    run = p.add_run(part[2:-2])
                    run.bold = True
                else:
                    p.add_run(part)

    doc.save(docx_path)
    print(f"SUCCESS: Docx generated at {docx_path}")

md_file = r'C:\Users\Admin\.gemini\antigravity-ide\brain\0045ef0f-024b-4f29-942e-60eac89a2cdb\Session10_BaiTapTongHop.md'
out_file = os.path.join(os.path.expanduser('~'), 'Downloads', 'Session10_BaiTapThucHanh_TongHop.docx')
create_rikkei_docx(md_file, out_file)
