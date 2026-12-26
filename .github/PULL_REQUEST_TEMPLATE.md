## Resumen / Summary
<!-- Explica qué cambia y por qué. / Explain what changed and why. -->

- **Tipo / Type:** `feat` | `fix` | `refactor` | `test` | `docs` | `perf` | `chore`
- **Requisito o issue / Requirement or issue:** `Refs: RF-xx / #xx`
- **Rama base / Base branch:** `develop` (GitFlow)

## Lista de verificación / Checklist
- [ ] `./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify` en verde / green
- [ ] Sin secretos, keystores, `local.properties` ni archivos personales
- [ ] Textos visibles localizados en español e inglés (`strings.xml`)
- [ ] Cumple accesibilidad WCAG 2.2 AA (contraste, 48 dp, TalkBack, 200 % fuente)
- [ ] Pruebas unitarias / regresión añadidas para el cambio
- [ ] Documentación / ADR / `CHANGELOG.md` actualizados (si aplica)
- [ ] Commits siguiendo Conventional Commits (sin trailers innecesarios)

## Evidencia / Evidence
<!-- Adjunta salidas de pruebas, capturas o mediciones de peso/rendimiento si aplica. -->
