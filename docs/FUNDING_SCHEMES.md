# Funding scheme catalog

Reviewed 28 September 2026. This is a catalog of scheme families for recording projects, not an exhaustive list of live funding calls or an eligibility checker. Each funder permits Other with a supplied scheme name. Closed schemes remain useful for recording past projects.

UKRI-MRC, UKRI-EPSRC and other UKRI appear as UKRI in the editable form. Innovate UK remains a separate choice to preserve the existing reporting convention, although it is part of UKRI. Stored historical snapshots must not be rewritten by display normalisation.

## Sources and naming

| Catalog entries | Official source | Interpretation |
| --- | --- | --- |
| MRC Proof of Concept, MRC Impact Acceleration Awards, Experimental Medicine | [UKRI MRC announcement](https://www.ukri.org/news/mrc-curiosity-driven-research-reopens-with-new-approach/) | DPFS became Proof of Concept; Gap Fund became Impact Acceleration Awards in July 2026. |
| MRC Impact Acceleration Accounts | [MRC institutional accounts](https://www.ukri.org/what-we-do/browse-our-areas-of-investment-and-support/mrc-impact-acceleration-accounts-previously-confidence-in-concept/) | Formerly Confidence in Concept. Accounts and Awards are distinct schemes. |
| BBSRC Proof of Concept | [BBSRC 2026 call](https://www.ukri.org/opportunity/ukri-translation-bbsrc-proof-of-concept-2026/) | Formerly Follow-on Fund. |
| UKRI Translation Proof of Concept | [Cross-council scheme](https://www.ukri.org/opportunity/ukri-translation-proof-of-concept/) | Separate from the MRC and BBSRC schemes. |
| EPSRC Impact Acceleration Accounts | [UKRI institutional IAA call](https://www.ukri.org/opportunity/improve-and-accelerate-the-impact-of-your-organisations-research/) | Institutional scheme; the source call is historical. |
| EPSRC Standard Research, New Investigator Award, New Horizons | [EPSRC funding types](https://www.ukri.org/councils/epsrc/guidance-for-applicants/types-of-funding-we-offer/) | Scheme families, not a statement that every call is open. |
| NIHR i4i PDA, Connect, FAST | [NIHR i4i](https://www.nihr.ac.uk/funding-programmes/invention-for-innovation) | The current central page lists these three streams. Challenge is retained as historical. Corrects the old Conenct typo for new selections. |
| NIHR EME, HTA, RfPB, HSDR | [NIHR Cambridge BRC programme guide](https://cambridgebrc.nihr.ac.uk/our-research/clinical-research-at-cuh/applying-for-funding-2/funding-sources/project-grants/nihr-funding-programmes/) | Programme-level options. |
| Wellcome DCF | [Cambridge CATS internal scheme](https://www.ats.cam.ac.uk/funding/joint-mrc-confidence-concept-cic-and-wellcome-trust-developing-concept-fund-dcf-call) | Developing Concept Fund, not Discovery or Discretionary funding. Source says the call is closed. |
| Wellcome Early-Career, Career Development, Discovery Awards | [Wellcome funding](https://wellcome.org/research-funding) | Current scheme families. |
| Biomedical Catalyst | [UKRI Biomedical Catalyst](https://www.ukri.org/what-we-do/browse-our-areas-of-investment-and-support/biomedical-catalyst/) | Innovate UK scheme family. |
| Knowledge Transfer Partnership | [UKRI partnership funding](https://www.ukri.org/what-we-do/commercialisation/working-in-partnership/) | Existing Innovate UK reporting convention retained. |
| BHF Translational, Translational Pump Priming, Project, Programme and Clinical Study awards/grants | [BHF funding catalog](https://www.bhf.org.uk/for-professionals/information-for-researchers/what-we-fund) | Selected scheme families relevant to project recording. |
| LifeArc Philanthropic Fund | [LifeArc scheme](https://www.lifearc.org/funding-call/philanthropic-fund/) | Source explicitly says paused/closed. |
| EIC Pathfinder, Transition, Accelerator | [European Commission EIC](https://research-and-innovation.ec.europa.eu/funding/funding-opportunities/funding-programmes-and-open-calls/horizon-europe/european-innovation-council_en) | Horizon Europe programmes. Existing Eu-Horizon stored value retained. |

## Historical data and integration contract

`editableFunders` returns a new array. `schemesFor` includes an existing selection verbatim even if it is absent from the catalog. Neither function mutates saved data.

`editableScheme` returns a form projection. An existing aggregate `schemeOverview` takes precedence. If it is empty, the projection joins every supplied legacy funder-specific scheme with its funder label. It also returns every legacy detail for display beside the editor. Multiple funders must never be resolved by taking only the first populated field.

The calling editor must retain the original row and its legacy fields on an unchanged save. It must display `legacyDetails` when populated so an existing aggregate scheme does not conceal additional historical information. `schemeOverviewOther` remains a separate existing form/API field and is not changed by these helpers. These helpers do not perform a persistence migration.

Do not claim this catalog covers every UKRI council, thematic competition, international programme or live call. Review the official sources before adding or renaming options. Add new labels without changing historical saved strings.
