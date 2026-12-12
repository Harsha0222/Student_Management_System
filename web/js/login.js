(function () {
  const form = document.getElementById("loginForm");
  const successBox = document.getElementById("loginSuccess");
  const errorBox = document.getElementById("loginError");
  const usernameInput = document.getElementById("username");
  const passwordInput = document.getElementById("password");
  const toggleBtn = document.getElementById("togglePassword");

  const params = new URLSearchParams(window.location.search);
  if (params.get("registered") === "1") {
    successBox.textContent = "Account created successfully. Please sign in.";
    successBox.classList.remove("hidden");
  }

  toggleBtn.addEventListener("click", function () {
    const isHidden = passwordInput.type === "password";
    passwordInput.type = isHidden ? "text" : "password";
    toggleBtn.textContent = isHidden ? "Hide" : "Show";
  });

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    successBox.classList.add("hidden");
    errorBox.classList.add("hidden");

    const payload = {
      username: usernameInput.value.trim(),
      password: passwordInput.value
    };

    try {
      const res = await fetch("/api/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });

      const data = await res.json();
      if (!res.ok) {
        errorBox.textContent = data.error || "Sign in failed.";
        errorBox.classList.remove("hidden");
        return;
      }

      window.location.href = "/index.html";
    } catch (err) {
      errorBox.textContent = "Unable to reach server.";
      errorBox.classList.remove("hidden");
    }
  });
})();
