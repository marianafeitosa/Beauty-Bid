import { useEffect, useState } from "react";
import { Navigate } from "react-router-dom";

import { api } from "../services/api";

function ProtectedRoute({ children, roles }) {
  const [usuario, setUsuario] = useState(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState(false);

  useEffect(() => {
    let ativo = true;

    async function verificarAcesso() {
      try {
        const dados = await api("/auth/me");

        if (!ativo) return;

        setUsuario(dados);
        setErro(false);
      } catch (e) {
        if (!ativo) return;

        console.error("Erro ao verificar usuário:", e);
        setUsuario(null);
        setErro(true);
      } finally {
        if (ativo) {
          setCarregando(false);
        }
      }
    }

    verificarAcesso();

    return () => {
      ativo = false;
    };
  }, []);

  if (carregando) {
    return (
      <div
        style={{
          minHeight: "100vh",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          fontFamily: "Arial, sans-serif",
        }}
      >
        Verificando acesso...
      </div>
    );
  }

  if (erro || !usuario) {
    return <Navigate to="/login" replace />;
  }

  if (
    roles &&
    !roles.includes(usuario.role)
  ) {
    return <Navigate to="/login" replace />;
  }

  return children;
}

export default ProtectedRoute;