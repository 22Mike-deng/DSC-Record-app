import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import LiRecordPrototype from "./LiRecordPrototype";

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <LiRecordPrototype />
  </StrictMode>,
);
