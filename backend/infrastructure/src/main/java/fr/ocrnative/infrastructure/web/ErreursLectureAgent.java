package fr.ocrnative.infrastructure.web;

import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Pannes des lectures agent (#115, #116). */
@RestControllerAdvice(assignableTypes = {DetailDossierControleur.class, DocumentDossierControleur.class})
public class ErreursLectureAgent {
}
