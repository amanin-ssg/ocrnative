import { Navigate, type RouteObject } from "react-router";
import { Layout } from "./shared/layout/Layout";
import { UsagerPage } from "./usager/UsagerPage";

export const routes: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      { index: true, element: <Navigate to="/usager" replace /> },
      { path: "usager", element: <UsagerPage /> },
    ],
  },
];
