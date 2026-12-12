(function () {
  const form = document.getElementById("registerForm");
  const errorBox = document.getElementById("registerError");
  const usernameInput = document.getElementById("username");
  const passwordInput = document.getElementById("password");
  const confirmInput = document.getElementById("confirmPassword");
  const togglePasswordBtn = document.getElementById("togglePassword");
  const toggleConfirmBtn = document.getElementById("toggleConfirm");

  function attachToggle(btn, input) {
    btn.addEventListener("click", function () {
      const isHidden = input.type === "password";
      input.type = isHidden ? "text" : "password";
      btn.textContent = isHidden ? "Hide" : "Show";
    });
  }

  attachToggle(togglePasswordBtn, passwordInput);
  attachToggle(toggleConfirmBtn, confirmInput);

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    errorBox.classList.add("hidden");

    if (passwordInput.value !== confirmInput.value) {
      errorBox.textContent = "Passwords do not match.";
      errorBox.classList.remove("hidden");
      return;
    }

    const payload = {
      username: usernameInput.value.trim(),
      password: passwordInput.value,
      confirmPassword: confirmInput.value
    };

    try {
      const res = await fetch("/api/register", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });

      const data = await res.json();
      if (!res.ok) {
        errorBox.textContent = data.error || "Could not create account.";
        errorBox.classList.remove("hidden");
        return;
      }

      window.location.href = "/login.html?registered=1";
    } catch (err) {
      errorBox.textContent = "Unable to reach server.";
      errorBox.classList.remove("hidden");
    }
  });
})();
