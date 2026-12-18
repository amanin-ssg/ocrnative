import { verifierContratBackendGateway } from "../../backend/backendGatewayContract";
import { BackendGatewayEnMemoire } from "./BackendGatewayEnMemoire";

verifierContratBackendGateway("Le faux en mémoire", (etat) => new BackendGatewayEnMemoire(etat));
