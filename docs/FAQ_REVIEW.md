# FAQ Medical Review Notice

> **A doctor or blood-bank medical officer must review every medical answer in `backend/src/main/resources/chat/faq.json` before public launch.**

## What to review

- All entries in categories `donation` and `health`
- Cooldown periods (currently 90 days men, 120 days women)
- Age and weight limits (currently 18–65, 50 kg)
- Haemoglobin threshold (currently 12.5 g/dL)
- Waiting periods for tattoos, dental work, surgery, travel, vaccines
- Eligibility conditions (diabetes, BP, thyroid, pregnancy, menstruation)
- Any answer that mentions a number, duration, or medical condition

## Safety rules already in place

- Every medical answer ends with "The blood bank's screening staff make the final decision."
- Jaanu never diagnoses, prescribes, or gives medicine doses.
- Emergency keywords (chest pain, suicide, etc.) bypass FAQ and return a fixed "call 112" response.
- No personal medical data is ever sent to the AI fallback.

## Review date

- [ ] Reviewed by: _______________
- [ ] Date: _______________
- [ ] Next review due: _______________
