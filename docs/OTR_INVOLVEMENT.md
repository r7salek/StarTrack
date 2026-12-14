# OTR involvement

Each entry records one person's involvement for one funding arrangement and period. A project can have several people. The same person can have multiple entries for different funding sources or periods. Entries can overlap and do not have to match the project or grant dates.

## Fields

- OTR member name. One person's name, without titles or numbers.
- Roles on this project. Multiple selections from the controlled list. These describe involvement, not employment titles or application permissions.
- Funding source. Project grant, OTR grant or internal funding, external funding, or Other with a description.
- Funding name or reference. Optional identification of the particular grant, funder or arrangement.
- Total allocated amount in GBP. The total personnel allocation for the entry's full period, not an annual amount. Zero is accepted. Amounts have at most two decimal places.
- FTE. Optional time commitment between zero and one, with at most two decimal places. For example, 0.2 means 20%. It is recorded for this entry. Do not repeat the full commitment across split-funding entries. The application does not sum overlapping FTE or infer unique-person capacity.
- Involvement start and end dates. The end cannot precede the start. Neither date is constrained to the project's funding period.
- Contribution or funding notes. Up to 255 characters.

Final saves require the member name, roles, funding source, total allocation and both involvement dates for every new entry. Private drafts can retain incomplete entries, but entered names, dates, amounts, FTE and selections must be valid. Other role and funding-source selections require descriptions before a final save.

## Roles

The dropdown includes Project Manager, Programme Manager, Translational Research Facilitator, Regulatory Manager or Adviser, Quality or QMS Adviser, PPIE Lead or Adviser, Partnerships or Industry Liaison, Project Administrator, Strategic or Portfolio Adviser, Digital Health or AI Adviser, Clinical Translation Adviser, Commercialisation Adviser, Impact or Evaluation Adviser, and Other.

Future-facing options are available for project recording. Their inclusion does not assert that OTR currently employs people under those formal titles.

## Totals and persistence

Recorded OTR personnel allocations are summed separately from project grants. They are not added to the grant total. The total includes only structured GBP amounts, not historical funding text, and is not a forecast of unentered allocations or spending to date.

Amounts and FTE travel through the API as decimal strings. The frontend sums integer pennies, without floating-point rounding. Create, edit and private draft restoration use the same form factory and serializer. Published edits produce a new snapshot. Earlier versions retain their allocations, roles and dates.

Migration V6 adds nullable fields to the existing otr_rows table. Roles use a JSON-text JPA converter and defensive list copies. New entries have involvementType set to personnel. Historical entries have a null involvementType and retain the original role, funding text and single recorded date. The application does not infer a funding amount, source, role selection or date range from those values. Empty historical placeholders are omitted when preparing a save, while any historical entry containing recorded information remains.

No personnel directory, salary calculation, currency conversion, automatic proration or cross-project capacity planning is implemented.
