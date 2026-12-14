# Knowledge outputs

Projects can record outputs when results become available. The create and edit forms use the same entry controls. An empty project has no pre-populated output rows. Use Add output to choose a category, then Add another to record a separate result.

## Entries and totals

Each publication has its own title, DOI or other reference, date, evidence link and notes. A publication entry records quantity one. Two publication entries record a total of two. A reference is optional because a DOI or final publication reference may not yet exist. The title is required before publishing a project version.

Patents have a title, application or patent number, date and Filed or Granted status. Policy influence has a title, document reference, date and scope. Spinouts have a company name and registration reference. Licensing agreements have an agreement title, reference, licensee, date and optional GBP value. Prototypes, products and partnerships have names, references, dates and evidence links. Partnership entries also capture the partner organisation.

Activity and people entries capture an explicit non-negative whole-number quantity with a category-specific label. Event attendees are recorded for the named event. Totals do not deduplicate people across events or projects, so they must not be presented as unique-person counts.

Financial entries capture a description, source organisation, reference, date and GBP amount. Commercialisation investment, other income and additional commercial R&D investment are separate categories. Additional commercial R&D investment should exclude investment already recorded as follow-on funding. These entries use amounts rather than output counts.

GBP values have at most two decimal places. Input and API responses preserve decimal strings; totals add integer pennies. No floating-point conversion is used for financial totals. Currency is currently GBP only.

## Drafts and validation

Outputs remain optional for project creation. Added entries can be incomplete in a private draft. Entered dates, links, counts and monetary values must be valid. Final publication requires each added entry's title and its applicable status, scope, count or amount. Links must use HTTP or HTTPS and must not contain embedded credentials.

Drafts retain all output fields. Published edits create a new project version. Earlier versions retain their output details.

## Historical records

Migration V5 adds nullable columns to the existing output_rows table. It does not change older output records. Rows without outputType are historical aggregates. Their recorded quantity and description remain intact; a historical quantity of two does not create two invented publication records. The interface labels historical aggregates separately from individual records.

Empty default rows from the older form are omitted when preparing a new save. A recorded zero or existing confirmation is retained.

## Scope

The category list follows the supplied Questionnaire guidance spreadsheet's knowledge exchange outcomes and retains knowledge exchange/public engagement activities from the previous form. This change does not implement reporting exports, unique-person deduplication, custom field definitions or automatic DOI lookup.
