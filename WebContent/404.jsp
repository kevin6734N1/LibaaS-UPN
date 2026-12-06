<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>404 - No Encontrado | LibaaS</title>
  <style>
    body {
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: #f8fafc;
      color: #1e293b;
      display: flex;
      align-items: center;
      justify-content: center;
      min-height: 100vh;
      margin: 0;
      padding: 20px;
      box-sizing: border-box;
    }
    .card {
      background: white;
      padding: 40px 30px;
      border-radius: 12px;
      box-shadow: 0 4px 16px rgba(0,0,0,0.08);
      text-align: center;
      max-width: 480px;
      width: 100%;
    }
    h1 {
      font-size: 3.5rem;
      margin: 0;
      color: #2563eb;
    }
    h2 {
      margin: 12px 0 16px;
      font-size: 1.4rem;
      color: #0f172a;
    }
    p {
      color: #64748b;
      line-height: 1.5;
      margin-bottom: 25px;
      font-size: 0.95rem;
    }
    a.btn-home {
      display: inline-block;
      background: #2563eb;
      color: white;
      text-decoration: none;
      padding: 11px 22px;
      border-radius: 6px;
      font-weight: 600;
      font-size: 0.95rem;
      transition: background 0.2s;
    }
    a.btn-home:hover {
      background: #1d4ed8;
    }
  </style>
</head>
<body>
  <div class="card">
    <h1>404</h1>
    <h2>Tienda o página no encontrada</h2>
    <p>La librería o página que estás buscando no existe, su dirección cambió o se encuentra inactiva.</p>
    <a href="${pageContext.request.contextPath}/brenda/" class="btn-home">Ir a la tienda principal</a>
  </div>
</body>
</html>
