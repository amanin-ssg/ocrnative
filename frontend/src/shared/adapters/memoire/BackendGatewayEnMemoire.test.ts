import { verifierContratBackendGateway } from "../../../test/contrats/backendGatewayContract";
import { BackendGatewayEnMemoire } from "./BackendGatewayEnMemoire";

verifierContratBackendGateway("Le faux en mémoire", (etat) => new BackendGatewayEnMemoire(etat));
