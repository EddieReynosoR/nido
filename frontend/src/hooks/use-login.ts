import { useMutation } from '@tanstack/react-query';
import { login } from '@/api/auth';
import { LOGIN_MUTATION_KEY } from '@/constants/const';

export function useLogin() {
  return useMutation({
    mutationKey: LOGIN_MUTATION_KEY,
    mutationFn: login,
  });
}
