# Academic ERP database design

**MT2026097 · Human Resources · Use case 4.3, Employee View Salary History**

Submit [MT2026097_Database_Design.pdf](MT2026097_Database_Design.pdf) as the single database design deliverable. It includes the conceptual class diagram, the logical schema and JPA mappings, and the complete implementation SQL.

| Editable source | What to edit |
| --- | --- |
| [design.html](design.html) | Document text, mapping tables, layout and contents. |
| [conceptual.svg](conceptual.svg) | Conceptual UML class diagram and association cardinalities. |
| [relational.svg](relational.svg) | Physical tables, key labels and foreign-key paths. |
| [build.py](build.py) | PDF generation from the HTML, both SVGs and the canonical SQL files. |

Rebuild from the repository root with Python 3 and an installed Chrome or Chromium browser. IBM Plex Sans and IBM Plex Mono give the submission typography. The source also specifies font fallbacks.

```bash
python3 docs/database-design/build.py
```

The build embeds both SVGs as vector artwork and includes the SQL directly from [create_academic_erp.sql](../../database/create_academic_erp.sql), [alter_academic_erp.sql](../../database/alter_academic_erp.sql) and [insert_academic_erp.sql](../../database/insert_academic_erp.sql). It uses a fresh browser profile and writes the final PDF beside the source. Render and review the page numbers and contents after editing. The build requires no running database, OAuth configuration or private employee data.

For database setup and the original requirement decisions, see [local setup](../../README.md#provision-a-local-mysql-schema) and the [approved design](../requirements.md).
