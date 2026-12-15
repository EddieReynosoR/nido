import {
  Card,
  CardHeader,
  CardTitle,
  CardDescription,
  CardContent,
  CardFooter,
} from './ui/card';
import { Input } from './ui/input';
import { Button } from './ui/button';
import { EyeOff, Eye, Loader2 } from 'lucide-react';

import { useState } from 'react';
import { loginSchema, type LoginSchema } from '@/lib/auth-schema';
import { FieldError, FieldGroup, FieldLabel, Field } from './ui/field';
import { Controller } from 'react-hook-form';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { InputGroup } from './ui/input-group';
import { useAuth } from '@/context/auth/AuthContext';
import { isDemoMode } from '@/lib/auth';

export default function LoginForm() {
  const form = useForm<LoginSchema>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      email: '',
      password: '',
    },
  });

  const [showPassword, setShowPassword] = useState<boolean>(false);

  const { login, isLogin, startDemo, canStartDemo, isStartingDemo } = useAuth();

  const onSubmit = (data: LoginSchema) => {
    login({ email: data.email, password: data.password });
  };

  return (
    <Card className="w-full max-w-md min-w-[450px]">
      <CardHeader className="space-y-1 text-center">
        <CardTitle className="text-2xl font-semibold tracking-tight text-balance">
          Welcome back
        </CardTitle>
        <CardDescription className="text-pretty">
          Sign in to your account to continue
        </CardDescription>
      </CardHeader>

      <form onSubmit={form.handleSubmit(onSubmit)} noValidate>
        <CardContent className="flex flex-col gap-4">
          <FieldGroup>
            <Controller
              name="email"
              control={form.control}
              render={({ field, fieldState }) => (
                <Field
                  data-invalid={fieldState.invalid}
                  className="flex flex-col gap-2"
                >
                  <FieldLabel htmlFor="email">Email</FieldLabel>
                  <Input
                    {...field}
                    id="email"
                    type="email"
                    placeholder="you@example.com"
                    aria-invalid={fieldState.invalid}
                  />
                  {fieldState.invalid && (
                    <FieldError errors={[fieldState.error]} />
                  )}
                </Field>
              )}
            />

            <Controller
              name="password"
              control={form.control}
              render={({ field, fieldState }) => (
                <Field
                  data-invalid={fieldState.invalid}
                  className="flex flex-col gap-2"
                >
                  <div className="flex items-center justify-between">
                    <FieldLabel htmlFor="password">Password</FieldLabel>
                    {!isDemoMode() && (
                      <a
                        href="#"
                        className="text-sm font-medium text-muted-foreground transition-colors hover:text-foreground"
                      >
                        Forgot password?
                      </a>
                    )}
                  </div>
                  <InputGroup className="relative">
                    <Input
                      {...field}
                      id="password"
                      type={showPassword ? 'text' : 'password'}
                      placeholder="Enter your password"
                      autoComplete="current-password"
                      className="pr-10"
                      aria-invalid={fieldState.invalid}
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      aria-label={
                        showPassword ? 'Hide password' : 'Show password'
                      }
                      className="absolute inset-y-0 right-0 flex items-center pr-3 text-muted-foreground transition-colors hover:text-foreground"
                    >
                      {showPassword ? (
                        <EyeOff className="size-4" />
                      ) : (
                        <Eye className="size-4" />
                      )}
                    </button>
                  </InputGroup>
                  {fieldState.invalid && (
                    <FieldError errors={[fieldState.error]} />
                  )}
                </Field>
              )}
            />
          </FieldGroup>

          <Button type="submit" className="w-full" disabled={isLogin}>
            {isLogin && <Loader2 className="size-4 animate-spin" />}
            {isLogin ? 'Signing in...' : 'Sign in'}
          </Button>
        </CardContent>
      </form>

      <CardFooter className="justify-center">
        {isDemoMode() ? (
          <p className="text-sm text-muted-foreground">
            Want to try Nido?{' '}
            <button
              type="button"
              onClick={startDemo}
              disabled={!canStartDemo || isStartingDemo}
              className="inline-flex cursor-pointer items-center gap-1 font-medium text-foreground underline-offset-4 hover:underline disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isStartingDemo && <Loader2 className="size-4 animate-spin" />}
              {isStartingDemo ? 'Preparing your demo...' : 'Try the demo'}
            </button>
          </p>
        ) : (
          <p className="text-sm text-muted-foreground">
            Don&apos;t have an account?{' '}
            <a
              href="#"
              className="font-medium text-foreground underline-offset-4 hover:underline"
            >
              Sign up
            </a>
          </p>
        )}
      </CardFooter>
    </Card>
  );
}
