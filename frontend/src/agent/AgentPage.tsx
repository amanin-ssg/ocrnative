import { Route, Routes } from "react-router";
import { PageNonTrouvee } from "../shared/erreur/PageNonTrouvee";
import { DossierPage } from "./dossier/DossierPage";
import { ListeDossiers } from "./liste/ListeDossiers";

/** Espace agent, chargé à la demande : ses pages forment un seul module. */
export function AgentPage() {
  return (
    <Routes>
      <Route index element={<ListeDossiers />} />
      <Route path="dossiers/:numero" element={<DossierPage />} />
      <Route path="*" element={<PageNonTrouvee />} />
    </Routes>
  );
}
