function newPasswordError(password) {
  if ([...password].length < 8) {
    return 'Use at least 8 characters for your password.';
  }
  if (!/\p{Uppercase}/u.test(password) || !/\p{Lowercase}/u.test(password) || !/\p{Decimal_Number}/u.test(password)) {
    return 'Include an uppercase letter, a lowercase letter, and a number.';
  }
  // BCrypt limits passwords to 72 bytes. A character may use more than one byte.
  if (new TextEncoder().encode(password).length > 72) {
    return 'Your password is too long. Try a shorter password.';
  }
  return '';
}
